package com.nexloko.lkl.module.hotel.service.app.card;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.WriteCardSectorDataVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CardSectorPayloadTest {
    private static final String COMMAND = "A4" + "12345678".repeat(4) + "123456";
    private static final List<String> BLOCKS = List.of(COMMAND.substring(0, 32),
            COMMAND.substring(32) + "000000000000000000000002",
            "30000000000000000000000000000003");

    @Test void nfcPayloadAndStoredSnapshotUseSameThreeBusinessBlocksWithoutKeyA() {
        CardServiceImpl service = new CardServiceImpl();
        StoreMapper stores = mock(StoreMapper.class);
        ReflectionTestUtils.setField(service, "storeMapper", stores);
        StoreDO store = store("DEADBEEFCAFE", 5);
        when(stores.selectByIdAndDeletedFalse(7L)).thenReturn(store);
        CardRecordDO record = new CardRecordDO(); record.setStoreId(7L); record.setCmd(COMMAND);

        WriteCardSectorDataVO payload = ReflectionTestUtils.invokeMethod(service, "buildCardSectorData", COMMAND, store);
        assertNotNull(payload);
        assertEquals(5, payload.getSector());
        assertEquals("DEADBEEFCAFE", payload.getSectorPwd());
        assertEquals(BLOCKS, payload.getData());
        assertTrue(payload.getData().stream().allMatch(block -> block.length() == 32));
        assertFalse(String.join("", payload.getData()).contains(store.getCardSectorPwd()));

        String content = ReflectionTestUtils.invokeMethod(service, "buildCardContent", record);
        assertNotNull(content);
        JSONObject snapshot = JSON.parseObject(content).getJSONArray("data").getJSONObject(0);
        assertEquals(payload.getSector(), snapshot.getInteger("sector"));
        assertEquals(payload.getSectorPwd(), snapshot.getString("sector_pwd"));
        assertEquals(payload.getData(), snapshot.getJSONArray("data").toJavaList(String.class));
    }

    @Test void eachSnapshotReadsCurrentDatabaseSectorAndKeyWithoutChangingBusinessBlocks() {
        CardServiceImpl service = new CardServiceImpl();
        StoreMapper stores = mock(StoreMapper.class);
        ReflectionTestUtils.setField(service, "storeMapper", stores);
        when(stores.selectByIdAndDeletedFalse(7L)).thenReturn(store("DEADBEEFCAFE", 5), store("FEDCBA654321", 6));
        CardRecordDO record = new CardRecordDO(); record.setStoreId(7L); record.setCmd(COMMAND);
        for (int i = 0; i < 2; i++) {
            String content = ReflectionTestUtils.invokeMethod(service, "buildCardContent", record);
            assertNotNull(content);
            JSONObject sector = JSON.parseObject(content).getJSONArray("data").getJSONObject(0);
            assertEquals(i == 0 ? "DEADBEEFCAFE" : "FEDCBA654321", sector.getString("sector_pwd"));
            assertEquals(i == 0 ? 5 : 6, sector.getIntValue("sector"));
            assertEquals(BLOCKS, sector.getJSONArray("data").toJavaList(String.class));
            assertFalse(String.join("", BLOCKS).contains(sector.getString("sector_pwd")));
        }
        verify(stores, times(2)).selectByIdAndDeletedFalse(7L);
    }

    private static StoreDO store(String password, int sector) {
        StoreDO store = new StoreDO(); store.setId(7L);
        store.setCardSector(sector); store.setCardSectorPwd(password);
        return store;
    }
}
