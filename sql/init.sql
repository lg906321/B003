CREATE DATABASE IF NOT EXISTS file_platform DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE file_platform;

CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '用户ID',
    username VARCHAR(50) NOT NULL UNIQUE COMMENT '用户名',
    password VARCHAR(255) NOT NULL COMMENT '密码',
    nickname VARCHAR(100) COMMENT '昵称',
    email VARCHAR(100) COMMENT '邮箱',
    status TINYINT DEFAULT 0 COMMENT '状态 0-正常 1-禁用(黑名单)',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记 0-未删除 1-已删除',
    INDEX idx_username (username),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

CREATE TABLE IF NOT EXISTS file_metadata (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '文件元数据ID',
    file_md5 VARCHAR(32) NOT NULL UNIQUE COMMENT '文件MD5值',
    filename VARCHAR(255) NOT NULL COMMENT '存储文件名',
    file_path VARCHAR(500) NOT NULL COMMENT '文件路径',
    file_size BIGINT NOT NULL COMMENT '文件大小(字节)',
    file_type VARCHAR(50) COMMENT '文件类型',
    content_type VARCHAR(100) COMMENT '内容类型',
    reference_count INT DEFAULT 1 COMMENT '引用计数',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_file_md5 (file_md5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文件元数据表';

CREATE TABLE IF NOT EXISTS file_info (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '文件ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    metadata_id BIGINT COMMENT '文件元数据ID',
    original_filename VARCHAR(255) NOT NULL COMMENT '原始文件名',
    file_md5 VARCHAR(32) COMMENT '文件MD5值',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT DEFAULT 0 COMMENT '删除标记 0-未删除 1-已删除',
    INDEX idx_user_id (user_id),
    INDEX idx_metadata_id (metadata_id),
    INDEX idx_file_md5 (file_md5),
    INDEX idx_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文件信息表';

CREATE TABLE IF NOT EXISTS file_chunk (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '分片ID',
    file_md5 VARCHAR(32) NOT NULL COMMENT '文件MD5值',
    chunk_number INT NOT NULL COMMENT '分片序号',
    chunk_size BIGINT NOT NULL COMMENT '分片大小(字节)',
    total_chunks INT NOT NULL COMMENT '总分片数',
    total_size BIGINT NOT NULL COMMENT '总文件大小(字节)',
    original_filename VARCHAR(255) NOT NULL COMMENT '原始文件名',
    chunk_path VARCHAR(500) NOT NULL COMMENT '分片存储路径',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    upload_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
    INDEX idx_file_md5 (file_md5),
    INDEX idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文件分片表';

CREATE TABLE IF NOT EXISTS file_process_task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '任务ID',
    file_info_id BIGINT NOT NULL COMMENT '文件信息ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    task_type VARCHAR(20) NOT NULL COMMENT '任务类型: VIDEO_TRANSCODE-视频转码, THUMBNAIL-缩略图生成',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态: PENDING-待处理, PROCESSING-处理中, SUCCESS-成功, FAILED-失败',
    source_path VARCHAR(500) COMMENT '源文件路径',
    target_path VARCHAR(500) COMMENT '目标文件路径',
    error_message TEXT COMMENT '错误信息',
    progress INT DEFAULT 0 COMMENT '进度: 0-100',
    create_time DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_file_info_id (file_info_id),
    INDEX idx_user_id (user_id),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文件处理任务表';
