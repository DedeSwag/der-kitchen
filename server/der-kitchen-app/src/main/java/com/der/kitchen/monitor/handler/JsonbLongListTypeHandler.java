package com.der.kitchen.monitor.handler;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;

/** PostgreSQL JSONB 与接收人 ID 数组之间的映射。 */
public class JsonbLongListTypeHandler extends BaseTypeHandler<List<Long>> {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<Long>> LIST_TYPE = new TypeReference<>() {};

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, List<Long> value, JdbcType jdbcType)
            throws SQLException {
        try {
            ps.setObject(i, MAPPER.writeValueAsString(value), Types.OTHER);
        } catch (JsonProcessingException exception) {
            throw new SQLException("接收人列表无法序列化", exception);
        }
    }

    @Override
    public List<Long> getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return read(rs.getString(columnName));
    }

    @Override
    public List<Long> getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return read(rs.getString(columnIndex));
    }

    @Override
    public List<Long> getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return read(cs.getString(columnIndex));
    }

    private List<Long> read(String json) throws SQLException {
        if (json == null) return null;
        try {
            return MAPPER.readValue(json, LIST_TYPE);
        } catch (JsonProcessingException exception) {
            throw new SQLException("数据库中的接收人列表不是合法 JSON 数组", exception);
        }
    }
}
