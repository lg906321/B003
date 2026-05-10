package com.example.file.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.file.dto.*;
import com.example.file.entity.FileInfo;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletResponse;
import java.util.List;

public interface FileService extends IService<FileInfo> {

    FileInfoVO upload(MultipartFile file, Long userId);

    void download(Long fileId, Long userId, HttpServletResponse response);

    boolean delete(Long fileId, Long userId);

    List<FileInfoVO> list(Long userId);

    CheckFileVO checkFile(CheckFileDTO checkFileDTO, Long userId);

    boolean uploadChunk(MultipartFile file, UploadChunkDTO uploadChunkDTO, Long userId);

    FileInfoVO mergeChunks(MergeChunkDTO mergeChunkDTO, Long userId);
}
