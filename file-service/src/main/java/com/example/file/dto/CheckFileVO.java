package com.example.file.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
@ApiModel("秒传检查响应")
public class CheckFileVO {

    @ApiModelProperty("是否存在（秒传标志）")
    private Boolean exist;

    @ApiModelProperty("已存在的文件信息")
    private FileInfoVO fileInfo;

    @ApiModelProperty("已上传的分片编号列表")
    private List<Integer> uploadedChunks;

    @ApiModelProperty("是否需要继续上传分片")
    private Boolean needUpload;
}
