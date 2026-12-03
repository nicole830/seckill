package com.example.seckill.repository;

import com.example.seckill.entity.User;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<User> MAPPER = (rs, rowNum) -> User.builder()
            .id(rs.getLong("id"))
            .username(rs.getString("username"))
            .passwordSalt(rs.getString("password_salt"))
            .passwordHash(rs.getString("password_hash"))
            .nickname(rs.getString("nickname"))
            .createdAt(rs.getTimestamp("created_at") == null
                    ? null : rs.getTimestamp("created_at").toLocalDateTime())
            .build();

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<User> findByUsername(String username) {
        List<User> list = jdbc.query("SELECT * FROM t_user WHERE username = ?", MAPPER, username);
        return list.stream().findFirst();
    }

    public int insert(User user) {
        return jdbc.update(
                "INSERT INTO t_user(username, password_salt, password_hash, nickname) VALUES(?,?,?,?)",
                user.getUsername(), user.getPasswordSalt(), user.getPasswordHash(), user.getNickname());
    }
}
