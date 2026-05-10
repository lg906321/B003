package com.example.file.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;

@Data
@ApiModel("合并分片请求")
public class MergeChunkDTO {

    @ApiModelProperty(value = "文件MD5", required = true)
    @NotBlank(message = "文件MD5不能为空")
    private String fileMd5;

    @ApiModelProperty(value = "原始文件名", required = true)
    @NotBlank(message = "原始文件名不能为空")
    private String filename;
}
