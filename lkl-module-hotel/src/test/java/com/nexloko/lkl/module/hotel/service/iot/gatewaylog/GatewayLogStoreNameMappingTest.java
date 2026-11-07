package com.nexloko.lkl.module.hotel.service.iot.gatewaylog;

import com.nexloko.lkl.framework.security.core.service.SecurityFrameworkService;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

/** 验证只对当前已筛选日志所涉及的门店批量补充中文名称。 */
class GatewayLogStoreNameMappingTest {

    @SuppressWarnings("unchecked")
    @Test
    void enrichesAuthorizedPageWithStoreName() {
        StoreMapper mapper = mock(StoreMapper.class);
        GatewayLogQueryService service = new GatewayLogQueryService(
                mock(MongoTemplate.class), mock(UserStoreService.class), mapper,
                mock(RoomMapper.class), mock(SecurityFrameworkService.class), mock(GatewayLogCaptureService.class));
        Document doc = new Document("storeId", 66L).append("ingestId", "example-log-001")
                .append("gatewayMac", "789F3800000D");
        StoreDO store = StoreDO.builder().id(66L).name("深圳南山门店").build();
        when(mapper.selectListByIds(anyCollection())).thenReturn(List.of(store));

        Map<Long, String> names = ReflectionTestUtils.invokeMethod(service, "storeNames", List.of(doc));
        Map<String, Object> result = ReflectionTestUtils.invokeMethod(service, "safe", doc, names);

        assertEquals("深圳南山门店", result.get("storeName"));
        assertEquals(66L, result.get("storeId"));
        assertFalse(result.containsKey("rawPayloadHex"));
        verify(mapper, times(1)).selectListByIds(anyCollection());
    }

    @SuppressWarnings("unchecked")
    @Test
    void noStoreIdMeansNoMysqlQuery() {
        StoreMapper mapper = mock(StoreMapper.class);
        GatewayLogQueryService service = new GatewayLogQueryService(
                mock(MongoTemplate.class), mock(UserStoreService.class), mapper,
                mock(RoomMapper.class), mock(SecurityFrameworkService.class), mock(GatewayLogCaptureService.class));
        Map<Long, String> names = ReflectionTestUtils.invokeMethod(service, "storeNames",
                Collections.singletonList(new Document("ingestId", "unassigned-log-1")));
        assertEquals(Collections.emptyMap(), names);
        verifyNoInteractions(mapper);
    }
}
