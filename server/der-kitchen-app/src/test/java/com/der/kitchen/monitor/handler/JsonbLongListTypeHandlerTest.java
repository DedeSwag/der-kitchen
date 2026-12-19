package com.der.kitchen.monitor.handler;

import org.apache.ibatis.type.JdbcType;
import org.junit.jupiter.api.Test;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class JsonbLongListTypeHandlerTest {
    private final JsonbLongListTypeHandler handler = new JsonbLongListTypeHandler();

    @Test
    void writesAndReadsJsonbRecipientIds() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);
        handler.setNonNullParameter(statement, 1, List.of(1L, 2L), JdbcType.OTHER);
        verify(statement).setObject(1, "[1,2]", Types.OTHER);
        ResultSet result = mock(ResultSet.class);
        when(result.getString("recipient_ids")).thenReturn("[1, 2]");
        assertThat(handler.getNullableResult(result, "recipient_ids")).containsExactly(1L, 2L);
    }

    @Test
    void rejectsMalformedStoredJson() throws Exception {
        ResultSet result = mock(ResultSet.class);
        when(result.getString(1)).thenReturn("invalid");
        assertThatThrownBy(() -> handler.getNullableResult(result, 1)).isInstanceOf(SQLException.class);
    }
}
