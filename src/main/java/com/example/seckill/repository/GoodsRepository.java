package com.example.seckill.repository;

import com.example.seckill.entity.Goods;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class GoodsRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<Goods> MAPPER = (rs, rowNum) -> Goods.builder()
            .id(rs.getLong("id"))
            .name(rs.getString("name"))
            .description(rs.getString("description"))
            .price(rs.getBigDecimal("price"))
            .stock(rs.getInt("stock"))
            .startTime(rs.getTimestamp("start_time") == null
                    ? null : rs.getTimestamp("start_time").toLocalDateTime())
            .endTime(rs.getTimestamp("end_time") == null
                    ? null : rs.getTimestamp("end_time").toLocalDateTime())
            .createdAt(rs.getTimestamp("created_at") == null
                    ? null : rs.getTimestamp("created_at").toLocalDateTime())
            .build();

    public GoodsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Goods> findAll() {
        return jdbc.query("SELECT * FROM t_goods ORDER BY id", MAPPER);
    }

    public Optional<Goods> findById(Long id) {
        List<Goods> list = jdbc.query("SELECT * FROM t_goods WHERE id = ?", MAPPER, id);
        return list.stream().findFirst();
    }

    /**
     * 原子扣减真实库存：只有库存大于 0 才会更新成功，防止超卖。
     */
    public int deductStock(Long id) {
        return jdbc.update("UPDATE t_goods SET stock = stock - 1 WHERE id = ? AND stock > 0", id);
    }
}
