package com.example.common.result;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ResultCode {

    SUCCESS(200, "操作成功"),
    ERROR(500, "系统异常"),
    PARAM_ERROR(400, "参数错误"),
    UNAUTHORIZED(401, "未授权"),
    FORBIDDEN(403, "禁止访问"),
    NOT_FOUND(404, "资源不存在"),
    
    USER_NOT_EXIST(1001, "用户不存在"),
    USER_PASSWORD_ERROR(1002, "密码错误"),
    USER_ALREADY_EXIST(1003, "用户已存在"),
    USER_DISABLED(1006, "账号已被禁用"),
    TOKEN_INVALID(1004, "Token无效"),
    TOKEN_EXPIRED(1005, "Token已过期"),
    
    FILE_UPLOAD_ERROR(2001, "文件上传失败"),
    FILE_DOWNLOAD_ERROR(2002, "文件下载失败"),
    FILE_DELETE_ERROR(2003, "文件删除失败"),
    FILE_NOT_EXIST(2004, "文件不存在"),
    FILE_TOO_LARGE(2005, "文件过大");

    private final Integer code;
    private final String message;
}
