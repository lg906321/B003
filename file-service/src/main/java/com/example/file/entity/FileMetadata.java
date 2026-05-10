package com.example.file.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("file_metadata")
public class FileMetadata {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String fileMd5;

    private String filename;

    private String filePath;

    private Long fileSize;

    private String fileType;

    private String contentType;

    private Integer referenceCount;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
