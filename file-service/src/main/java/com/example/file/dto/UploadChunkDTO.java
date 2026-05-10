package com.example.file.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Data
@ApiModel("分片上传请求")
public class UploadChunkDTO {

    @ApiModelProperty(value = "文件MD5", required = true)
    @NotBlank(message = "文件MD5不能为空")
    private String fileMd5;

    @ApiModelProperty(value = "分片序号（从1开始）", required = true)
    @NotNull(message = "分片序号不能为空")
    private Integer chunkNumber;

    @ApiModelProperty(value = "分片大小(字节)", required = true)
    @NotNull(message = "分片大小不能为空")
    private Long chunkSize;

    @ApiModelProperty(value = "总分片数", required = true)
    @NotNull(message = "总分片数不能为空")
    private Integer totalChunks;

    @ApiModelProperty(value = "总文件大小(字节)", required = true)
    @NotNull(message = "总文件大小不能为空")
    private Long totalSize;

    @ApiModelProperty(value = "原始文件名", required = true)
    @NotBlank(message = "原始文件名不能为空")
    private String filename;
}
