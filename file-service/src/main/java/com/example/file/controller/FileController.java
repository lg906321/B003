package com.example.file.controller;

import com.example.common.result.Result;
import com.example.file.dto.*;
import com.example.file.service.FileProcessTaskService;
import com.example.file.service.FileService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletResponse;
import java.util.List;

@Api(tags = "文件接口")
@RestController
@RequestMapping("/api/files")
public class FileController {

    @Autowired
    private FileService fileService;

    @Autowired
    private FileProcessTaskService fileProcessTaskService;

    @ApiOperation("文件秒传检查")
    @PostMapping("/check")
    public Result<CheckFileVO> checkFile(
            @Validated @RequestBody CheckFileDTO checkFileDTO,
            @RequestHeader("X-User-Id") Long userId) {
        CheckFileVO checkFileVO = fileService.checkFile(checkFileDTO, userId);
        return Result.success(checkFileVO);
    }

    @ApiOperation("普通文件上传（支持秒传）")
    @PostMapping("/upload")
    public Result<FileInfoVO> upload(
            @ApiParam("文件") @RequestParam("file") MultipartFile file,
            @RequestHeader("X-User-Id") Long userId) {
        FileInfoVO fileInfoVO = fileService.upload(file, userId);
        return Result.success("上传成功", fileInfoVO);
    }

    @ApiOperation("分片上传（断点续传）")
    @PostMapping("/upload/chunk")
    public Result<Boolean> uploadChunk(
            @ApiParam("分片文件") @RequestParam("file") MultipartFile file,
            @Validated UploadChunkDTO uploadChunkDTO,
            @RequestHeader("X-User-Id") Long userId) {
        boolean result = fileService.uploadChunk(file, uploadChunkDTO, userId);
        return Result.success("分片上传成功", result);
    }

    @ApiOperation("合并分片")
    @PostMapping("/upload/merge")
    public Result<FileInfoVO> mergeChunks(
            @Validated @RequestBody MergeChunkDTO mergeChunkDTO,
            @RequestHeader("X-User-Id") Long userId) {
        FileInfoVO fileInfoVO = fileService.mergeChunks(mergeChunkDTO, userId);
        return Result.success("合并成功", fileInfoVO);
    }

    @ApiOperation("文件下载")
    @GetMapping("/download/{fileId}")
    public void download(
            @ApiParam("文件ID") @PathVariable Long fileId,
            @RequestHeader("X-User-Id") Long userId,
            HttpServletResponse response) {
        fileService.download(fileId, userId, response);
    }

    @ApiOperation("文件删除")
    @DeleteMapping("/{fileId}")
    public Result<Boolean> delete(
            @ApiParam("文件ID") @PathVariable Long fileId,
            @RequestHeader("X-User-Id") Long userId) {
        boolean result = fileService.delete(fileId, userId);
        return Result.success("删除成功", result);
    }

    @ApiOperation("文件列表查询")
    @GetMapping("/list")
    public Result<List<FileInfoVO>> list(@RequestHeader("X-User-Id") Long userId) {
        List<FileInfoVO> fileList = fileService.list(userId);
        return Result.success(fileList);
    }

    @ApiOperation("查询文件处理任务状态（按任务ID）")
    @GetMapping("/process/task/{taskId}")
    public Result<ProcessTaskVO> getProcessTask(
            @ApiParam("任务ID") @PathVariable Long taskId,
            @RequestHeader("X-User-Id") Long userId) {
        ProcessTaskVO taskVO = fileProcessTaskService.getTaskById(taskId, userId);
        return Result.success(taskVO);
    }

    @ApiOperation("查询文件的所有处理任务（按文件ID）")
    @GetMapping("/process/file/{fileInfoId}")
    public Result<List<ProcessTaskVO>> getProcessTasksByFile(
            @ApiParam("文件信息ID") @PathVariable Long fileInfoId,
            @RequestHeader("X-User-Id") Long userId) {
        List<ProcessTaskVO> tasks = fileProcessTaskService.getTasksByFileInfoId(fileInfoId, userId);
        return Result.success(tasks);
    }

    @ApiOperation("查询用户的所有处理任务")
    @GetMapping("/process/list")
    public Result<List<ProcessTaskVO>> getProcessTasksByUser(
            @RequestHeader("X-User-Id") Long userId) {
        List<ProcessTaskVO> tasks = fileProcessTaskService.getTasksByUserId(userId);
        return Result.success(tasks);
    }
}
