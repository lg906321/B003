package com.example.file.service.impl;

import cn.hutool.core.io.FileTypeUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.exception.BusinessException;
import com.example.common.result.ResultCode;
import com.example.file.config.MinioConfig;
import com.example.file.dto.*;
import com.example.file.entity.FileChunk;
import com.example.file.entity.FileInfo;
import com.example.file.entity.FileMetadata;
import com.example.file.mapper.FileChunkMapper;
import com.example.file.mapper.FileInfoMapper;
import com.example.file.mapper.FileMetadataMapper;
import com.example.file.service.FileProcessProducer;
import com.example.file.service.FileService;
import io.minio.*;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PostConstruct;
import javax.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Slf4j
@Service
public class FileServiceImpl extends ServiceImpl<FileInfoMapper, FileInfo> implements FileService {

    @Autowired
    private MinioClient minioClient;

    @Autowired
    private MinioConfig minioConfig;

    @Autowired
    private FileMetadataMapper fileMetadataMapper;

    @Autowired
    private FileChunkMapper fileChunkMapper;

    @Autowired
    private FileProcessProducer fileProcessProducer;

    @PostConstruct
    public void initBucket() {
        try {
            boolean found = minioClient.bucketExists(BucketExistsArgs.builder().bucket(minioConfig.getBucketName()).build());
            if (!found) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(minioConfig.getBucketName()).build());
            }
        } catch (Exception e) {
            log.error("初始化MinIO Bucket失败: {}", e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @SneakyThrows
    public FileInfoVO upload(MultipartFile file, Long userId) {
        String originalFilename = file.getOriginalFilename();
        if (!StringUtils.hasText(originalFilename)) {
            throw new BusinessException("文件名不能为空");
        }

        String fileMd5 = DigestUtil.md5Hex(file.getInputStream());

        FileMetadata metadata = getOrCreateMetadata(file, fileMd5);

        FileInfo fileInfo = createFileInfo(metadata.getId(), fileMd5, originalFilename, userId);

        fileProcessProducer.submitFileProcessTask(fileInfo.getId(), userId);

        return convertToVO(fileInfo, metadata);
    }

    @Override
    @SneakyThrows
    public void download(Long fileId, Long userId, HttpServletResponse response) {
        FileInfo fileInfo = getById(fileId);
        if (fileInfo == null) {
            throw new BusinessException(ResultCode.FILE_NOT_EXIST);
        }
        if (!fileInfo.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }

        FileMetadata metadata = fileMetadataMapper.selectById(fileInfo.getMetadataId());
        if (metadata == null) {
            throw new BusinessException(ResultCode.FILE_NOT_EXIST);
        }

        try (InputStream inputStream = minioClient.getObject(GetObjectArgs.builder()
                .bucket(minioConfig.getBucketName())
                .object(metadata.getFilePath())
                .build())) {
            
            response.setContentType(metadata.getContentType());
            response.setHeader("Content-Disposition", "attachment; filename=" + 
                    URLEncoder.encode(fileInfo.getOriginalFilename(), StandardCharsets.UTF_8.name()));
            
            byte[] buffer = new byte[1024];
            int len;
            while ((len = inputStream.read(buffer)) != -1) {
                response.getOutputStream().write(buffer, 0, len);
            }
            response.getOutputStream().flush();
        } catch (Exception e) {
            log.error("文件下载失败: {}", e.getMessage());
            throw new BusinessException(ResultCode.FILE_DOWNLOAD_ERROR);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long fileId, Long userId) {
        FileInfo fileInfo = getById(fileId);
        if (fileInfo == null) {
            throw new BusinessException(ResultCode.FILE_NOT_EXIST);
        }
        if (!fileInfo.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN);
        }

        FileMetadata metadata = fileMetadataMapper.selectById(fileInfo.getMetadataId());
        if (metadata != null) {
            metadata.setReferenceCount(metadata.getReferenceCount() - 1);
            fileMetadataMapper.updateById(metadata);

            if (metadata.getReferenceCount() <= 0) {
                try {
                    minioClient.removeObject(RemoveObjectArgs.builder()
                            .bucket(minioConfig.getBucketName())
                            .object(metadata.getFilePath())
                            .build());
                } catch (Exception e) {
                    log.error("删除MinIO文件失败: {}", e.getMessage());
                }
                fileMetadataMapper.deleteById(metadata.getId());
            }
        }

        return removeById(fileId);
    }

    @Override
    public List<FileInfoVO> list(Long userId) {
        LambdaQueryWrapper<FileInfo> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(FileInfo::getUserId, userId)
                .orderByDesc(FileInfo::getCreateTime);
        List<FileInfo> fileInfos = list(queryWrapper);
        
        List<Long> metadataIds = fileInfos.stream()
                .map(FileInfo::getMetadataId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        
        Map<Long, FileMetadata> metadataMap = new HashMap<>();
        if (!metadataIds.isEmpty()) {
            List<FileMetadata> metadataList = fileMetadataMapper.selectBatchIds(metadataIds);
            metadataMap = metadataList.stream()
                    .collect(Collectors.toMap(FileMetadata::getId, m -> m));
        }

        final Map<Long, FileMetadata> finalMetadataMap = metadataMap;
        return fileInfos.stream()
                .map(fi -> convertToVO(fi, finalMetadataMap.get(fi.getMetadataId())))
                .collect(Collectors.toList());
    }

    @Override
    public CheckFileVO checkFile(CheckFileDTO checkFileDTO, Long userId) {
        String fileMd5 = checkFileDTO.getFileMd5();

        LambdaQueryWrapper<FileMetadata> metadataQuery = new LambdaQueryWrapper<>();
        metadataQuery.eq(FileMetadata::getFileMd5, fileMd5);
        FileMetadata metadata = fileMetadataMapper.selectOne(metadataQuery);

        if (metadata != null && metadata.getFileSize().equals(checkFileDTO.getFileSize())) {
            FileInfo fileInfo = createFileInfo(metadata.getId(), fileMd5, checkFileDTO.getFilename(), userId);
            
            metadata.setReferenceCount(metadata.getReferenceCount() + 1);
            fileMetadataMapper.updateById(metadata);

            fileProcessProducer.submitFileProcessTask(fileInfo.getId(), userId);

            return CheckFileVO.builder()
                    .exist(true)
                    .fileInfo(convertToVO(fileInfo, metadata))
                    .uploadedChunks(Collections.emptyList())
                    .needUpload(false)
                    .build();
        }

        LambdaQueryWrapper<FileChunk> chunkQuery = new LambdaQueryWrapper<>();
        chunkQuery.eq(FileChunk::getFileMd5, fileMd5)
                .eq(FileChunk::getUserId, userId);
        List<FileChunk> uploadedChunks = fileChunkMapper.selectList(chunkQuery);

        List<Integer> uploadedChunkNumbers = uploadedChunks.stream()
                .map(FileChunk::getChunkNumber)
                .collect(Collectors.toList());

        return CheckFileVO.builder()
                .exist(false)
                .fileInfo(null)
                .uploadedChunks(uploadedChunkNumbers)
                .needUpload(true)
                .build();
    }

    @Override
    @SneakyThrows
    public boolean uploadChunk(MultipartFile file, UploadChunkDTO uploadChunkDTO, Long userId) {
        String fileMd5 = uploadChunkDTO.getFileMd5();
        Integer chunkNumber = uploadChunkDTO.getChunkNumber();

        LambdaQueryWrapper<FileChunk> existQuery = new LambdaQueryWrapper<>();
        existQuery.eq(FileChunk::getFileMd5, fileMd5)
                .eq(FileChunk::getChunkNumber, chunkNumber)
                .eq(FileChunk::getUserId, userId);
        FileChunk existChunk = fileChunkMapper.selectOne(existQuery);
        if (existChunk != null) {
            return true;
        }

        String datePath = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String chunkPath = "chunks/" + fileMd5 + "/" + datePath + "/" + chunkNumber;

        try (InputStream inputStream = file.getInputStream()) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(minioConfig.getBucketName())
                    .object(chunkPath)
                    .stream(inputStream, file.getSize(), -1)
                    .contentType(file.getContentType())
                    .build());
        } catch (Exception e) {
            log.error("分片上传失败: {}", e.getMessage());
            throw new BusinessException(ResultCode.FILE_UPLOAD_ERROR);
        }

        FileChunk chunk = new FileChunk();
        chunk.setFileMd5(fileMd5);
        chunk.setChunkNumber(chunkNumber);
        chunk.setChunkSize(uploadChunkDTO.getChunkSize());
        chunk.setTotalChunks(uploadChunkDTO.getTotalChunks());
        chunk.setTotalSize(uploadChunkDTO.getTotalSize());
        chunk.setOriginalFilename(uploadChunkDTO.getFilename());
        chunk.setChunkPath(chunkPath);
        chunk.setUserId(userId);
        chunk.setUploadTime(LocalDateTime.now());
        fileChunkMapper.insert(chunk);

        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @SneakyThrows
    public FileInfoVO mergeChunks(MergeChunkDTO mergeChunkDTO, Long userId) {
        String fileMd5 = mergeChunkDTO.getFileMd5();
        String originalFilename = mergeChunkDTO.getFilename();

        LambdaQueryWrapper<FileMetadata> metadataQuery = new LambdaQueryWrapper<>();
        metadataQuery.eq(FileMetadata::getFileMd5, fileMd5);
        FileMetadata existMetadata = fileMetadataMapper.selectOne(metadataQuery);
        if (existMetadata != null) {
            FileInfo fileInfo = createFileInfo(existMetadata.getId(), fileMd5, originalFilename, userId);
            
            existMetadata.setReferenceCount(existMetadata.getReferenceCount() + 1);
            fileMetadataMapper.updateById(existMetadata);
            
            clearChunks(fileMd5, userId);
            
            return convertToVO(fileInfo, existMetadata);
        }

        LambdaQueryWrapper<FileChunk> chunkQuery = new LambdaQueryWrapper<>();
        chunkQuery.eq(FileChunk::getFileMd5, fileMd5)
                .eq(FileChunk::getUserId, userId)
                .orderByAsc(FileChunk::getChunkNumber);
        List<FileChunk> chunks = fileChunkMapper.selectList(chunkQuery);

        if (chunks.isEmpty()) {
            throw new BusinessException("没有找到上传的分片");
        }

        FileChunk firstChunk = chunks.get(0);
        Integer totalChunks = firstChunk.getTotalChunks();
        if (chunks.size() != totalChunks) {
            throw new BusinessException("分片不完整，请继续上传剩余分片");
        }

        String extension = originalFilename.contains(".") ? 
                originalFilename.substring(originalFilename.lastIndexOf(".")) : "";
        String filename = IdUtil.simpleUUID() + extension;
        String datePath = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String filePath = datePath + "/" + filename;

        List<InputStream> inputStreams = new ArrayList<>();
        String contentType = "application/octet-stream";
        String fileType = null;

        for (FileChunk chunk : chunks) {
            try {
                InputStream chunkStream = minioClient.getObject(GetObjectArgs.builder()
                        .bucket(minioConfig.getBucketName())
                        .object(chunk.getChunkPath())
                        .build());
                inputStreams.add(chunkStream);
                
                if (chunk.getChunkNumber() == 1) {
                    byte[] firstBytes = new byte[Math.min(1024, (int) chunk.getChunkSize())];
                    chunkStream.mark(1024);
                    int read = chunkStream.read(firstBytes);
                    if (read > 0) {
                        fileType = FileTypeUtil.getType(new ByteArrayInputStream(firstBytes));
                        contentType = "application/octet-stream";
                    }
                    chunkStream.reset();
                }
            } catch (Exception e) {
                log.error("读取分片失败: {}", e.getMessage());
                throw new BusinessException("读取分片失败");
            }
        }

        try (SequenceInputStream mergedStream = new SequenceInputStream(Collections.enumeration(inputStreams))) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(minioConfig.getBucketName())
                    .object(filePath)
                    .stream(mergedStream, firstChunk.getTotalSize(), -1)
                    .contentType(contentType)
                    .build());
        } catch (Exception e) {
            log.error("合并文件失败: {}", e.getMessage());
            throw new BusinessException(ResultCode.FILE_UPLOAD_ERROR);
        }

        FileMetadata metadata = new FileMetadata();
        metadata.setFileMd5(fileMd5);
        metadata.setFilename(filename);
        metadata.setFilePath(filePath);
        metadata.setFileSize(firstChunk.getTotalSize());
        metadata.setFileType(fileType);
        metadata.setContentType(contentType);
        metadata.setReferenceCount(1);
        metadata.setCreateTime(LocalDateTime.now());
        metadata.setUpdateTime(LocalDateTime.now());
        fileMetadataMapper.insert(metadata);

        FileInfo fileInfo = createFileInfo(metadata.getId(), fileMd5, originalFilename, userId);

        clearChunks(fileMd5, userId);

        fileProcessProducer.submitFileProcessTask(fileInfo.getId(), userId);

        return convertToVO(fileInfo, metadata);
    }

    private FileMetadata getOrCreateMetadata(MultipartFile file, String fileMd5) {
        LambdaQueryWrapper<FileMetadata> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(FileMetadata::getFileMd5, fileMd5);
        FileMetadata metadata = fileMetadataMapper.selectOne(queryWrapper);

        if (metadata != null) {
            metadata.setReferenceCount(metadata.getReferenceCount() + 1);
            fileMetadataMapper.updateById(metadata);
            return metadata;
        }

        String originalFilename = file.getOriginalFilename();
        String extension = originalFilename != null && originalFilename.contains(".") ? 
                originalFilename.substring(originalFilename.lastIndexOf(".")) : "";
        String filename = IdUtil.simpleUUID() + extension;
        String datePath = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        String filePath = datePath + "/" + filename;

        try (InputStream inputStream = file.getInputStream()) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(minioConfig.getBucketName())
                    .object(filePath)
                    .stream(inputStream, file.getSize(), -1)
                    .contentType(file.getContentType())
                    .build());
        } catch (Exception e) {
            log.error("文件上传失败: {}", e.getMessage());
            throw new BusinessException(ResultCode.FILE_UPLOAD_ERROR);
        }

        metadata = new FileMetadata();
        try {
            metadata.setFileMd5(fileMd5);
            metadata.setFilename(filename);
            metadata.setFilePath(filePath);
            metadata.setFileSize(file.getSize());
            metadata.setFileType(FileTypeUtil.getType(file.getInputStream()));
            metadata.setContentType(file.getContentType());
        } catch (Exception e) {
            log.error("获取文件信息失败: {}", e.getMessage());
        }
        metadata.setReferenceCount(1);
        metadata.setCreateTime(LocalDateTime.now());
        metadata.setUpdateTime(LocalDateTime.now());
        fileMetadataMapper.insert(metadata);

        return metadata;
    }

    private FileInfo createFileInfo(Long metadataId, String fileMd5, String originalFilename, Long userId) {
        FileInfo fileInfo = new FileInfo();
        fileInfo.setUserId(userId);
        fileInfo.setMetadataId(metadataId);
        fileInfo.setFileMd5(fileMd5);
        fileInfo.setOriginalFilename(originalFilename);
        fileInfo.setCreateTime(LocalDateTime.now());
        fileInfo.setUpdateTime(LocalDateTime.now());
        fileInfo.setDeleted(0);
        save(fileInfo);
        return fileInfo;
    }

    private void clearChunks(String fileMd5, Long userId) {
        LambdaQueryWrapper<FileChunk> chunkQuery = new LambdaQueryWrapper<>();
        chunkQuery.eq(FileChunk::getFileMd5, fileMd5)
                .eq(FileChunk::getUserId, userId);
        List<FileChunk> chunks = fileChunkMapper.selectList(chunkQuery);

        for (FileChunk chunk : chunks) {
            try {
                minioClient.removeObject(RemoveObjectArgs.builder()
                        .bucket(minioConfig.getBucketName())
                        .object(chunk.getChunkPath())
                        .build());
            } catch (Exception e) {
                log.error("删除分片失败: {}", e.getMessage());
            }
        }

        fileChunkMapper.delete(chunkQuery);
    }

    private FileInfoVO convertToVO(FileInfo fileInfo, FileMetadata metadata) {
        FileInfoVO.FileInfoVOBuilder builder = FileInfoVO.builder()
                .id(fileInfo.getId())
                .userId(fileInfo.getUserId())
                .originalFilename(fileInfo.getOriginalFilename())
                .createTime(fileInfo.getCreateTime());

        if (metadata != null) {
            builder.filename(metadata.getFilename())
                    .filePath(metadata.getFilePath())
                    .fileType(metadata.getFileType())
                    .fileSize(metadata.getFileSize());
        }

        return builder.build();
    }
}
