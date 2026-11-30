package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.nexloko.lkl.framework.datapermission.config.LklDataPermissionAutoConfiguration;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WxBindQrCodeMapperTest {
    @Test
    void locksTheMatchedSceneWithValidMysqlSyntaxAfterInterceptorRewriting() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.getUpdateCount()).thenReturn(-1);

        MybatisConfiguration config = new MybatisConfiguration();
        config.setEnvironment(new Environment("test", new JdbcTransactionFactory(), dataSource));
        MybatisPlusInterceptor plugins = new MybatisPlusInterceptor();
        // The scan callback disables data rules; the interceptor still parses and re-renders the SELECT.
        LklDataPermissionAutoConfiguration permissions = new LklDataPermissionAutoConfiguration();
        permissions.dataPermissionRuleHandler(plugins, permissions.dataPermissionRuleFactory(List.of()));
        config.addInterceptor(plugins);
        config.addMapper(WxBindQrCodeMapper.class);

        try (SqlSession session = new MybatisSqlSessionFactoryBuilder().build(config).openSession()) {
            WxBindQrCodeMapper mapper = session.getMapper(WxBindQrCodeMapper.class);
            mapper.lockBySceneStr("test-scene");
        }

        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(connection).prepareStatement(sql.capture());
        String executed = sql.getValue();
        assertTrue(executed.contains("scene_str = ?"), executed);
        assertTrue(executed.endsWith("FOR UPDATE"), executed);
    }
}
