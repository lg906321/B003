package com.example.file.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("file_process_task")
public class FileProcessTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long fileInfoId;

    private Long userId;

    private String taskType;

    private String status;

    private String sourcePath;

    private String targetPath;

    private String errorMessage;

    private Integer progress;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
