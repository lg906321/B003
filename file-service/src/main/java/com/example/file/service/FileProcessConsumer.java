package com.example.file.service;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.file.config.MinioConfig;
import com.example.file.config.RabbitMQConfig;
import com.example.file.dto.FileProcessMessage;
import com.example.file.entity.FileProcessTask;
import com.example.file.mapper.FileProcessTaskMapper;
import com.rabbitmq.client.Channel;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileProcessConsumer {

    private final FileProcessTaskMapper fileProcessTaskMapper;
    private final MinioClient minioClient;
    private final MinioConfig minioConfig;

    private static final int THUMBNAIL_WIDTH = 320;
    private static final int THUMBNAIL_HEIGHT = 240;

    @RabbitListener(queues = RabbitMQConfig.VIDEO_TRANSCODE_QUEUE)
    public void processVideoTranscode(FileProcessMessage message,
                                       Channel channel,
                                       @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        log.info("开始处理视频转码任务, fileInfoId: {}", message.getFileInfoId());

        try {
            updateTaskStatus(message.getFileInfoId(), "VIDEO_TRANSCODE", "PROCESSING", 10);

            simulateVideoTranscode(message);

            updateTaskStatus(message.getFileInfoId(), "VIDEO_TRANSCODE", "SUCCESS", 100);

            channel.basicAck(deliveryTag, false);
            log.info("视频转码任务处理完成, fileInfoId: {}", message.getFileInfoId());
        } catch (Exception e) {
            log.error("视频转码任务处理失败, fileInfoId: {}", message.getFileInfoId(), e);
            updateTaskFailed(message.getFileInfoId(), "VIDEO_TRANSCODE", e.getMessage());
            try {
                channel.basicNack(deliveryTag, false, false);
            } catch (Exception ex) {
                log.error("消息确认失败: {}", ex.getMessage());
            }
        }
    }

    @RabbitListener(queues = RabbitMQConfig.THUMBNAIL_QUEUE)
    public void processThumbnail(FileProcessMessage message,
                                  Channel channel,
                                  @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        log.info("开始处理缩略图生成任务, fileInfoId: {}", message.getFileInfoId());

        try {
            updateTaskStatus(message.getFileInfoId(), "THUMBNAIL", "PROCESSING", 10);

            String thumbnailPath = generateThumbnail(message);

            updateTaskSuccess(message.getFileInfoId(), "THUMBNAIL", thumbnailPath, 100);

            channel.basicAck(deliveryTag, false);
            log.info("缩略图生成任务处理完成, fileInfoId: {}", message.getFileInfoId());
        } catch (Exception e) {
            log.error("缩略图生成任务处理失败, fileInfoId: {}", message.getFileInfoId(), e);
            updateTaskFailed(message.getFileInfoId(), "THUMBNAIL", e.getMessage());
            try {
                channel.basicNack(deliveryTag, false, false);
            } catch (Exception ex) {
                log.error("消息确认失败: {}", ex.getMessage());
            }
        }
    }

    private void simulateVideoTranscode(FileProcessMessage message) throws Exception {
        log.info("模拟视频转码: {} -> MP4", message.getOriginalFilename());
        Thread.sleep(2000);
        updateTaskStatus(message.getFileInfoId(), "VIDEO_TRANSCODE", "PROCESSING", 30);
        Thread.sleep(1000);
        updateTaskStatus(message.getFileInfoId(), "VIDEO_TRANSCODE", "PROCESSING", 60);
        Thread.sleep(1000);
        updateTaskStatus(message.getFileInfoId(), "VIDEO_TRANSCODE", "PROCESSING", 90);

        String transcodedPath = generateTranscodedPath(message);
        try (InputStream inputStream = minioClient.getObject(GetObjectArgs.builder()
                .bucket(minioConfig.getBucketName())
                .object(message.getFilePath())
                .build())) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(minioConfig.getBucketName())
                    .object(transcodedPath)
                    .stream(inputStream, message.getFileSize(), -1)
                    .contentType("video/mp4")
                    .build());
        }

        updateTaskSuccess(message.getFileInfoId(), "VIDEO_TRANSCODE", transcodedPath, 100);
    }

    private String generateThumbnail(FileProcessMessage message) throws Exception {
        log.info("生成缩略图: {}", message.getOriginalFilename());

        try (InputStream inputStream = minioClient.getObject(GetObjectArgs.builder()
                .bucket(minioConfig.getBucketName())
                .object(message.getFilePath())
                .build())) {

            BufferedImage originalImage = ImageIO.read(inputStream);
            if (originalImage == null) {
                throw new Exception("无法读取图片文件");
            }

            BufferedImage thumbnail = createThumbnail(originalImage);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(thumbnail, "jpg", baos);
            byte[] thumbnailBytes = baos.toByteArray();

            String thumbnailPath = generateThumbnailPath(message);

            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(minioConfig.getBucketName())
                    .object(thumbnailPath)
                    .stream(new ByteArrayInputStream(thumbnailBytes), thumbnailBytes.length, -1)
                    .contentType("image/jpeg")
                    .build());

            return thumbnailPath;
        }
    }

    private BufferedImage createThumbnail(BufferedImage originalImage) {
        int originalWidth = originalImage.getWidth();
        int originalHeight = originalImage.getHeight();

        double scale = Math.min(
                (double) THUMBNAIL_WIDTH / originalWidth,
                (double) THUMBNAIL_HEIGHT / originalHeight
        );

        int newWidth = (int) (originalWidth * scale);
        int newHeight = (int) (originalHeight * scale);

        Image scaledImage = originalImage.getScaledInstance(newWidth, newHeight, Image.SCALE_SMOOTH);
        BufferedImage thumbnail = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);

        Graphics2D g2d = thumbnail.createGraphics();
        g2d.drawImage(scaledImage, 0, 0, null);
        g2d.dispose();

        return thumbnail;
    }

    private String generateTranscodedPath(FileProcessMessage message) {
        String originalPath = message.getFilePath();
        int lastDotIndex = originalPath.lastIndexOf('.');
        String basePath = lastDotIndex > 0 ? originalPath.substring(0, lastDotIndex) : originalPath;
        return basePath + "_transcoded_" + IdUtil.simpleUUID() + ".mp4";
    }

    private String generateThumbnailPath(FileProcessMessage message) {
        String originalPath = message.getFilePath();
        int lastDotIndex = originalPath.lastIndexOf('.');
        String basePath = lastDotIndex > 0 ? originalPath.substring(0, lastDotIndex) : originalPath;
        return basePath + "_thumbnail_" + IdUtil.simpleUUID() + ".jpg";
    }

    private void updateTaskStatus(Long fileInfoId, String taskType, String status, Integer progress) {
        try {
            LambdaQueryWrapper<FileProcessTask> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(FileProcessTask::getFileInfoId, fileInfoId)
                    .eq(FileProcessTask::getTaskType, taskType);
            FileProcessTask task = fileProcessTaskMapper.selectOne(queryWrapper);
            if (task != null) {
                task.setStatus(status);
                task.setProgress(progress);
                task.setUpdateTime(LocalDateTime.now());
                fileProcessTaskMapper.updateById(task);
            }
        } catch (Exception e) {
            log.error("更新任务状态失败: {}", e.getMessage());
        }
    }

    private void updateTaskSuccess(Long fileInfoId, String taskType, String targetPath, Integer progress) {
        try {
            LambdaQueryWrapper<FileProcessTask> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(FileProcessTask::getFileInfoId, fileInfoId)
                    .eq(FileProcessTask::getTaskType, taskType);
            FileProcessTask task = fileProcessTaskMapper.selectOne(queryWrapper);
            if (task != null) {
                task.setStatus("SUCCESS");
                task.setTargetPath(targetPath);
                task.setProgress(progress);
                task.setUpdateTime(LocalDateTime.now());
                fileProcessTaskMapper.updateById(task);
            }
        } catch (Exception e) {
            log.error("更新任务成功状态失败: {}", e.getMessage());
        }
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
        } catch (Exception e) {
            log.error("更新任务失败状态失败: {}", e.getMessage());
        }
    }
}
