package com.nexloko.lkl.module.system.service.permission;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.nexloko.lkl.module.system.dal.dataobject.permission.MenuDO;
import com.nexloko.lkl.module.system.dal.mysql.permission.MenuMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MenuPermissionQueryTest {
    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void permissionResolutionQueriesOnlyEnabledDirectMenuNodes() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), MenuDO.class);
        MenuMapper mapper = mock(MenuMapper.class, CALLS_REAL_METHODS);
        doReturn(Collections.emptyList()).when(mapper).selectList(any(Wrapper.class));

        mapper.selectListByPermission("hotel:device:update");

        ArgumentCaptor<Wrapper<MenuDO>> query = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper).selectList(query.capture());
        LambdaQueryWrapper<MenuDO> wrapper = (LambdaQueryWrapper<MenuDO>) query.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("permission ="), sql);
        assertTrue(sql.contains("status ="), "disabled permission nodes must be excluded: " + sql);
        assertEquals(2, wrapper.getParamNameValuePairs().size());
        assertTrue(wrapper.getParamNameValuePairs().containsValue("hotel:device:update"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(0), "only status=0 (enabled) may authorize APIs");
    }
}
