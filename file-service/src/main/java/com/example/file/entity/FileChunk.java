package com.example.file.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("file_chunk")
public class FileChunk {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String fileMd5;

    private Integer chunkNumber;

    private Long chunkSize;

    private Integer totalChunks;

    private Long totalSize;

    private String originalFilename;

    private String chunkPath;

    private Long userId;

    private LocalDateTime uploadTime;
}
