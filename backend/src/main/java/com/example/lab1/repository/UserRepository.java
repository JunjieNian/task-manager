package com.example.lab1.repository;

import com.example.lab1.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * 用户持久化接口，对应 {@code users} 表。
 * <p>
 * 提供按用户名查询的方法，用于认证与注册时校验用户唯一性。
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * 根据用户名查询用户。
     *
     * @param username 用户名
     * @return 若存在则返回 {@link User} 的包装，否则为 {@link Optional#empty()}
     */
    Optional<User> findByUsername(String username);
}