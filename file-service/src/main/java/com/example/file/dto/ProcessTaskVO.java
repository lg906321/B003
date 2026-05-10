package com.example.file.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@ApiModel("文件处理任务响应")
public class ProcessTaskVO {

    @ApiModelProperty("任务ID")
    private Long id;

    @ApiModelProperty("文件信息ID")
    private Long fileInfoId;

    @ApiModelProperty("任务类型: VIDEO_TRANSCODE-视频转码, THUMBNAIL-缩略图生成")
    private String taskType;

    @ApiModelProperty("状态: PENDING-待处理, PROCESSING-处理中, SUCCESS-成功, FAILED-失败")
    private String status;

    @ApiModelProperty("目标文件路径")
    private String targetPath;

    @ApiModelProperty("错误信息")
    private String errorMessage;

    @ApiModelProperty("进度: 0-100")
    private Integer progress;

    @ApiModelProperty("创建时间")
    private LocalDateTime createTime;

    @ApiModelProperty("更新时间")
    private LocalDateTime updateTime;
}
