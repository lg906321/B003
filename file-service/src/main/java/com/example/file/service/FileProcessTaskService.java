package com.example.file.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.file.dto.ProcessTaskVO;
import com.example.file.entity.FileProcessTask;
import com.example.file.mapper.FileProcessTaskMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileProcessTaskService {

    private final FileProcessTaskMapper fileProcessTaskMapper;

    public ProcessTaskVO getTaskById(Long taskId, Long userId) {
        FileProcessTask task = fileProcessTaskMapper.selectById(taskId);
        if (task == null) {
            return null;
        }
        if (!task.getUserId().equals(userId)) {
            return null;
        }
        return convertToVO(task);
    }

    public List<ProcessTaskVO> getTasksByFileInfoId(Long fileInfoId, Long userId) {
        LambdaQueryWrapper<FileProcessTask> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(FileProcessTask::getFileInfoId, fileInfoId)
                .eq(FileProcessTask::getUserId, userId)
                .orderByDesc(FileProcessTask::getCreateTime);
        List<FileProcessTask> tasks = fileProcessTaskMapper.selectList(queryWrapper);
        return tasks.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    public List<ProcessTaskVO> getTasksByUserId(Long userId) {
        LambdaQueryWrapper<FileProcessTask> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(FileProcessTask::getUserId, userId)
                .orderByDesc(FileProcessTask::getCreateTime);
        List<FileProcessTask> tasks = fileProcessTaskMapper.selectList(queryWrapper);
        return tasks.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    private ProcessTaskVO convertToVO(FileProcessTask task) {
        return ProcessTaskVO.builder()
                .id(task.getId())
                .fileInfoId(task.getFileInfoId())
                .taskType(task.getTaskType())
                .status(task.getStatus())
                .targetPath(task.getTargetPath())
                .errorMessage(task.getErrorMessage())
                .progress(task.getProgress())
                .createTime(task.getCreateTime())
                .updateTime(task.getUpdateTime())
                .build();
    }
}
