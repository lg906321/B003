package com.example.user.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.result.Result;
import com.example.user.dto.UserStatusDTO;
import com.example.user.entity.User;
import com.example.user.service.UserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import io.swagger.annotations.ApiParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Api(tags = "用户管理接口")
@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserService userService;

    @ApiOperation("查询用户状态")
    @GetMapping("/status/{userId}")
    public Result<Boolean> checkUserStatus(
            @ApiParam("用户ID") @PathVariable Long userId) {
        boolean disabled = userService.isUserDisabled(userId);
        return Result.success(disabled);
    }

    @ApiOperation("更新用户状态（添加/移除黑名单）")
    @PostMapping("/status")
    public Result<Boolean> updateUserStatus(
            @Validated @RequestBody UserStatusDTO userStatusDTO) {
        boolean result = userService.updateUserStatus(
                userStatusDTO.getUserId(),
                userStatusDTO.getStatus()
        );
        String message = userStatusDTO.getStatus() == 1 ? "已添加到黑名单" : "已从黑名单移除";
        return Result.success(message, result);
    }

    @ApiOperation("查询所有用户列表")
    @GetMapping("/list")
    public Result<List<User>> listUsers() {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.orderByDesc(User::getCreateTime);
        List<User> users = userService.list(queryWrapper);
        users.forEach(u -> u.setPassword(null));
        return Result.success(users);
    }

    @ApiOperation("查询黑名单用户列表")
    @GetMapping("/blacklist")
    public Result<List<User>> getBlacklist() {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getStatus, 1)
                .orderByDesc(User::getUpdateTime);
        List<User> users = userService.list(queryWrapper);
        users.forEach(u -> u.setPassword(null));
        return Result.success(users);
    }
}
