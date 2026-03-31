package com.example.lab1.security;

import com.example.lab1.entity.User;
import com.example.lab1.repository.UserRepository;
import java.util.Collections;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * 根据用户名加载用户详细信息，供 Spring Security 使用。
 * <p>
 * 由于我们采用 JWT 方式，这里的 UserDetails 主要用于权限体系（目前权限为空），
 * 实际业务中的 userId 通过 JWT 载荷获取。
 */
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserRepository userRepository;

    public UserDetailsServiceImpl(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("用户不存在: " + username));

        // 直接使用 Spring Security 的 User 对象，权限暂时为空集合
        return org.springframework.security.core.userdetails.User
                .withUsername(user.getUsername())
                .password(user.getPasswordHash())  // 注意：这里传入的是加密后的密码，但实际密码校验由 JWT 完成，此处无需密码比对
                .authorities(Collections.emptyList())
                .build();
    }
}