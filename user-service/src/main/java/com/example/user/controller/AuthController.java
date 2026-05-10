package com.example.user.controller;

import com.example.common.result.Result;
import com.example.user.dto.LoginDTO;
import com.example.user.dto.LoginVO;
import com.example.user.dto.RegisterDTO;
import com.example.user.service.UserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Api(tags = "认证接口")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private UserService userService;

    @ApiOperation("用户注册")
    @PostMapping("/register")
    public Result<Boolean> register(@Validated @RequestBody RegisterDTO registerDTO) {
        boolean result = userService.register(registerDTO);
        return Result.success("注册成功", result);
    }

    @ApiOperation("用户登录")
    @PostMapping("/login")
    public Result<LoginVO> login(@Validated @RequestBody LoginDTO loginDTO) {
        LoginVO loginVO = userService.login(loginDTO);
        return Result.success("登录成功", loginVO);
    }
}
