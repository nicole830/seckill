package com.example.seckill.service;

import com.example.seckill.dto.LoginRequest;
import com.example.seckill.dto.LoginResponse;
import com.example.seckill.dto.RegisterRequest;
import com.example.seckill.entity.User;
import com.example.seckill.exception.BusinessException;
import com.example.seckill.repository.UserRepository;
import com.example.seckill.util.JwtUtil;
import com.example.seckill.util.PasswordUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;

    public LoginResponse register(RegisterRequest req) {
        if (userRepository.findByUsername(req.username()).isPresent()) {
            throw new BusinessException("用户名已存在");
        }
        String salt = PasswordUtil.newSalt();
        String hash = PasswordUtil.hash(req.password(), salt);
        String nickname = (req.nickname() == null || req.nickname().isBlank())
                ? req.username() : req.nickname();
        User user = User.builder()
                .username(req.username())
                .passwordSalt(salt)
                .passwordHash(hash)
                .nickname(nickname)
                .build();
        userRepository.insert(user);
        // 注册成功后直接返回登录态
        return login(new LoginRequest(req.username(), req.password()));
    }

    public LoginResponse login(LoginRequest req) {
        User user = userRepository.findByUsername(req.username())
                .orElseThrow(() -> new BusinessException("用户名或密码错误"));
        if (!PasswordUtil.verify(req.password(), user.getPasswordSalt(), user.getPasswordHash())) {
            throw new BusinessException("用户名或密码错误");
        }
        String token = jwtUtil.generate(user.getId(), user.getUsername());
        return new LoginResponse(token, user.getUsername(), user.getNickname());
    }
}
