package com.example.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.user.dto.LoginDTO;
import com.example.user.dto.LoginVO;
import com.example.user.dto.RegisterDTO;
import com.example.user.entity.User;

public interface UserService extends IService<User> {

    boolean register(RegisterDTO registerDTO);

    LoginVO login(LoginDTO loginDTO);

    boolean isUserDisabled(Long userId);

    boolean updateUserStatus(Long userId, Integer status);
}
