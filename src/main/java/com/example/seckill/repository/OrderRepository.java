package com.example.seckill.repository;

import com.example.seckill.entity.SeckillOrder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class OrderRepository {

    private final JdbcTemplate jdbc;

    private static final RowMapper<SeckillOrder> MAPPER = (rs, rowNum) -> SeckillOrder.builder()
            .id(rs.getLong("id"))
            .orderNo(rs.getString("order_no"))
            .userId(rs.getLong("user_id"))
            .goodsId(rs.getLong("goods_id"))
            .goodsName(rs.getString("goods_name"))
            .price(rs.getBigDecimal("price"))
            .status(rs.getInt("status"))
            .createdAt(rs.getTimestamp("created_at") == null
                    ? null : rs.getTimestamp("created_at").toLocalDateTime())
            .build();

    public OrderRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int insert(SeckillOrder order) {
        return jdbc.update(
                "INSERT INTO t_seckill_order(id, order_no, user_id, goods_id, goods_name, price, status) "
                        + "VALUES(?,?,?,?,?,?,?)",
                order.getId(), order.getOrderNo(), order.getUserId(), order.getGoodsId(),
                order.getGoodsName(), order.getPrice(), order.getStatus());
    }

    public List<SeckillOrder> findByUserId(Long userId) {
        return jdbc.query("SELECT * FROM t_seckill_order WHERE user_id = ? ORDER BY id DESC", MAPPER, userId);
    }

    public boolean existsByOrderNo(String orderNo) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_seckill_order WHERE order_no = ?", Integer.class, orderNo);
        return count != null && count > 0;
    }
}
