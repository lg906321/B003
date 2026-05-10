package com.example.file.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.file.config.RabbitMQConfig;
import com.example.file.dto.FileProcessMessage;
import com.example.file.entity.FileInfo;
import com.example.file.entity.FileMetadata;
import com.example.file.entity.FileProcessTask;
import com.example.file.mapper.FileInfoMapper;
import com.example.file.mapper.FileMetadataMapper;
import com.example.file.mapper.FileProcessTaskMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileProcessProducer {

    private final RabbitTemplate rabbitTemplate;
    private final FileInfoMapper fileInfoMapper;
    private final FileMetadataMapper fileMetadataMapper;
    private final FileProcessTaskMapper fileProcessTaskMapper;

    private static final Set<String> VIDEO_TYPES = Set.of(
            "mp4", "avi", "mov", "wmv", "flv", "mkv", "webm", "m4v", "3gp"
    );

    private static final Set<String> IMAGE_TYPES = Set.of(
            "jpg", "jpeg", "png", "gif", "bmp", "webp", "tiff", "svg"
    );

    @Async
    @Transactional(rollbackFor = Exception.class)
    public void submitFileProcessTask(Long fileInfoId, Long userId) {
        FileInfo fileInfo = fileInfoMapper.selectById(fileInfoId);
        if (fileInfo == null) {
            log.warn("文件信息不存在: {}", fileInfoId);
            return;
        }

        FileMetadata metadata = fileMetadataMapper.selectById(fileInfo.getMetadataId());
        if (metadata == null) {
            log.warn("文件元数据不存在: {}", fileInfo.getMetadataId());
            return;
        }

        String fileType = metadata.getFileType();
        String contentType = metadata.getContentType();

        FileProcessMessage message = FileProcessMessage.builder()
                .fileInfoId(fileInfoId)
                .userId(userId)
                .fileMd5(fileInfo.getFileMd5())
                .originalFilename(fileInfo.getOriginalFilename())
                .filePath(metadata.getFilePath())
                .contentType(contentType)
                .fileSize(metadata.getFileSize())
                .fileType(fileType)
                .build();

        if (isVideoFile(fileType, contentType)) {
            sendVideoTranscodeMessage(message);
            sendThumbnailMessage(message);
        } else if (isImageFile(fileType, contentType)) {
            sendThumbnailMessage(message);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void sendVideoTranscodeMessage(FileProcessMessage message) {
        try {
            LambdaQueryWrapper<FileProcessTask> existQuery = new LambdaQueryWrapper<>();
            existQuery.eq(FileProcessTask::getFileInfoId, message.getFileInfoId())
                    .eq(FileProcessTask::getTaskType, "VIDEO_TRANSCODE");
            FileProcessTask existTask = fileProcessTaskMapper.selectOne(existQuery);
            if (existTask != null) {
                log.info("视频转码任务已存在: {}", existTask.getId());
                return;
            }

            FileProcessTask task = createTask(message, "VIDEO_TRANSCODE");
            fileProcessTaskMapper.insert(task);

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.FILE_PROCESS_EXCHANGE,
                    RabbitMQConfig.VIDEO_TRANSCODE_ROUTING_KEY,
                    message
            );
            log.info("发送视频转码消息成功, fileInfoId: {}", message.getFileInfoId());
        } catch (Exception e) {
            log.error("发送视频转码消息失败: {}", e.getMessage(), e);
            updateTaskFailed(message.getFileInfoId(), "VIDEO_TRANSCODE", e.getMessage());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void sendThumbnailMessage(FileProcessMessage message) {
        try {
            LambdaQueryWrapper<FileProcessTask> existQuery = new LambdaQueryWrapper<>();
            existQuery.eq(FileProcessTask::getFileInfoId, message.getFileInfoId())
                    .eq(FileProcessTask::getTaskType, "THUMBNAIL");
            FileProcessTask existTask = fileProcessTaskMapper.selectOne(existQuery);
            if (existTask != null) {
                log.info("缩略图生成任务已存在: {}", existTask.getId());
                return;
            }

            FileProcessTask task = createTask(message, "THUMBNAIL");
            fileProcessTaskMapper.insert(task);

            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.FILE_PROCESS_EXCHANGE,
                    RabbitMQConfig.THUMBNAIL_ROUTING_KEY,
                    message
            );
            log.info("发送缩略图生成消息成功, fileInfoId: {}", message.getFileInfoId());
        } catch (Exception e) {
            log.error("发送缩略图生成消息失败: {}", e.getMessage(), e);
            updateTaskFailed(message.getFileInfoId(), "THUMBNAIL", e.getMessage());
        }
    }

    private FileProcessTask createTask(FileProcessMessage message, String taskType) {
        FileProcessTask task = new FileProcessTask();
        task.setFileInfoId(message.getFileInfoId());
        task.setUserId(message.getUserId());
        task.setTaskType(taskType);
        task.setStatus("PENDING");
        task.setSourcePath(message.getFilePath());
        task.setProgress(0);
        task.setCreateTime(LocalDateTime.now());
        task.setUpdateTime(LocalDateTime.now());
        return task;
    }

    private void updateTaskFailed(Long fileInfoId, String taskType, String errorMessage) {
        try {
            LambdaQueryWrapper<FileProcessTask> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(FileProcessTask::getFileInfoId, fileInfoId)
                    .eq(FileProcessTask::getTaskType, taskType);
            FileProcessTask task = fileProcessTaskMapper.selectOne(queryWrapper);
            if (task != null) {
                task.setStatus("FAILED");
                task.setErrorMessage(errorMessage);
                task.setUpdateTime(LocalDateTime.now());
                fileProcessTaskMapper.updateById(task);
            }
        } catch (Exception ex) {
            log.error("更新任务状态失败: {}", ex.getMessage());
        }
    }

    private boolean isVideoFile(String fileType, String contentType) {
        if (fileType != null && VIDEO_TYPES.contains(fileType.toLowerCase())) {
            return true;
        }
        return contentType != null && contentType.startsWith("video/");
    }

    private boolean isImageFile(String fileType, String contentType) {
        if (fileType != null && IMAGE_TYPES.contains(fileType.toLowerCase())) {
            return true;
        }
        return contentType != null && contentType.startsWith("image/");
    }
}
