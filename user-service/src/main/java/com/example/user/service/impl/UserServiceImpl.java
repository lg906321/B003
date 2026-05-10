package com.example.user.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.exception.BusinessException;
import com.example.common.result.ResultCode;
import com.example.common.utils.JwtUtils;
import com.example.user.dto.LoginDTO;
import com.example.user.dto.LoginVO;
import com.example.user.dto.RegisterDTO;
import com.example.user.entity.User;
import com.example.user.mapper.UserMapper;
import com.example.user.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private static final String USER_STATUS_CACHE_KEY = "user:status:";

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Override
    public boolean register(RegisterDTO registerDTO) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getUsername, registerDTO.getUsername());
        User existUser = getOne(queryWrapper);
        if (existUser != null) {
            throw new BusinessException(ResultCode.USER_ALREADY_EXIST);
        }

        User user = new User();
        user.setUsername(registerDTO.getUsername());
        user.setPassword(BCrypt.hashpw(registerDTO.getPassword()));
        user.setNickname(registerDTO.getNickname() != null ? registerDTO.getNickname() : registerDTO.getUsername());
        user.setEmail(registerDTO.getEmail());
        user.setStatus(0);
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        user.setDeleted(0);

        return save(user);
    }

    @Override
    public LoginVO login(LoginDTO loginDTO) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getUsername, loginDTO.getUsername());
        User user = getOne(queryWrapper);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_EXIST);
        }

        if (!BCrypt.checkpw(loginDTO.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.USER_PASSWORD_ERROR);
        }

        if (user.getStatus() != null && user.getStatus() == 1) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }

        String token = JwtUtils.generateToken(user.getId(), user.getUsername());

        cacheUserStatus(user.getId(), user.getStatus());

        return LoginVO.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .token(token)
                .build();
    }

    @Override
    public boolean isUserDisabled(Long userId) {
        String cachedStatus = redisTemplate.opsForValue().get(USER_STATUS_CACHE_KEY + userId);
        if (cachedStatus != null) {
            return "1".equals(cachedStatus);
        }

        User user = getById(userId);
        if (user == null) {
            return true;
        }

        cacheUserStatus(user.getId(), user.getStatus());

        return user.getStatus() != null && user.getStatus() == 1;
    }

    @Override
    public boolean updateUserStatus(Long userId, Integer status) {
        User user = getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_EXIST);
        }

        user.setStatus(status);
        user.setUpdateTime(LocalDateTime.now());
        boolean result = updateById(user);

        if (result) {
            cacheUserStatus(userId, status);
            log.info("用户状态已更新, userId: {}, status: {}", userId, status);
        }

        return result;
    }

    private void cacheUserStatus(Long userId, Integer status) {
        try {
            String statusStr = status == null ? "0" : status.toString();
            redisTemplate.opsForValue().set(
                    USER_STATUS_CACHE_KEY + userId,
                    statusStr,
                    Duration.ofHours(24)
            );
        } catch (Exception e) {
            log.warn("缓存用户状态失败: {}", e.getMessage());
        }
    }
}
