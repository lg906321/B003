package com.example.file.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileProcessMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long fileInfoId;
    private Long userId;
    private String fileMd5;
    private String originalFilename;
    private String filePath;
    private String contentType;
    private Long fileSize;
    private String fileType;
}
