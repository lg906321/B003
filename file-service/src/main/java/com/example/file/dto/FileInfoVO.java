package com.example.file.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@ApiModel("文件信息响应")
public class FileInfoVO {

    @ApiModelProperty("文件ID")
    private Long id;

    @ApiModelProperty("用户ID")
    private Long userId;

    @ApiModelProperty("原始文件名")
    private String originalFilename;

    @ApiModelProperty("存储文件名")
    private String filename;

    @ApiModelProperty("文件路径")
    private String filePath;

    @ApiModelProperty("文件类型")
    private String fileType;

    @ApiModelProperty("文件大小(字节)")
    private Long fileSize;

    @ApiModelProperty("创建时间")
    private LocalDateTime createTime;
}
