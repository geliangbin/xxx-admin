package com.nexloko.lkl.module.hotel.service.devicebindrecord;

import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 只验证位置绑定历史的投影规则，不依赖线上数据库。 */
class DeviceBindRecordPositionDisplayTest {

    private DeviceBindRecordRespVO resp(Long oldStoreId, Long newStoreId) {
        DeviceBindRecordRespVO value = new DeviceBindRecordRespVO();
        value.setOldStoreId(oldStoreId);
        value.setNewStoreId(newStoreId);
        if (oldStoreId != null) value.setOldStoreName("体验店");
        if (newStoreId != null) value.setNewStoreName("体验店");
        return value;
    }

    private DeviceBindRecordDO positionAction(int action, Long oldStoreId, Long newStoreId, String position) {
        return DeviceBindRecordDO.builder()
                .relationType("ROOM")
                .bindRole("GATEWAY")
                .actionType(action)
                .oldStoreId(oldStoreId)
                .newStoreId(newStoreId)
                .oldRoomId(oldStoreId == null ? null : 0L)
                .newRoomId(newStoreId == null ? null : 0L)
                .position(position)
                .build();
    }

    @Test
    void bindShouldShowNewStoreAndHistoricalPosition() {
        DeviceBindRecordDO record = positionAction(1, null, 10L, "一楼前台");
        DeviceBindRecordRespVO vo = resp(null, 10L);
        DeviceBindRecordServiceImpl.decorateStorePositionBinding(record, vo, "ROOM", false, true);

        assertNull(vo.getOldRoomLabel());
        assertNull(vo.getOldStoreName());
        assertNull(vo.getNewRoomId());
        assertEquals("一楼前台", vo.getPosition());
        assertEquals("一楼前台", vo.getNewPosition());
        assertEquals("位置：一楼前台", vo.getNewRoomLabel());
    }

    @Test
    void legacyUnbindShouldMoveOldLocationFromNewFieldsForDisplayOnly() {
        DeviceBindRecordDO record = positionAction(2, null, 10L, "大堂入口");
        DeviceBindRecordRespVO vo = resp(null, 10L);
        DeviceBindRecordServiceImpl.decorateStorePositionBinding(record, vo, "ROOM", false, true);

        assertEquals(10L, vo.getOldStoreId());
        assertEquals("体验店", vo.getOldStoreName());
        assertEquals("位置：大堂入口", vo.getOldRoomLabel());
        assertEquals("大堂入口", vo.getOldPosition());
        assertNull(vo.getNewStoreId());
        assertNull(vo.getNewRoomLabel());
    }

    @Test
    void newUnbindShouldShowOnlyOldPosition() {
        DeviceBindRecordDO record = positionAction(2, 10L, null, "电梯厅");
        DeviceBindRecordRespVO vo = resp(10L, null);
        DeviceBindRecordServiceImpl.decorateStorePositionBinding(record, vo, "ROOM", true, false);

        assertEquals("位置：电梯厅", vo.getOldRoomLabel());
        assertEquals("电梯厅", vo.getOldPosition());
        assertNull(vo.getNewStoreId());
    }

    @Test
    void missingHistoricalPositionMustNotInventAName() {
        DeviceBindRecordDO record = positionAction(2, 10L, null, null);
        DeviceBindRecordRespVO vo = resp(10L, null);
        DeviceBindRecordServiceImpl.decorateStorePositionBinding(record, vo, "ROOM", true, false);
        assertNull(vo.getOldPosition());
        assertEquals("位置未记录", vo.getOldRoomLabel());
    }

    @Test
    void ordinaryRoomBindShouldNotBeRewritten() {
        DeviceBindRecordDO record = positionAction(1, null, 10L, null);
        record.setNewRoomId(701L);
        DeviceBindRecordRespVO vo = resp(null, 10L);
        vo.setNewRoomId(701L);
        vo.setNewRoomLabel("701房");
        DeviceBindRecordServiceImpl.decorateStorePositionBinding(record, vo, "ROOM", false, true);
        assertEquals("701房", vo.getNewRoomLabel());
        assertEquals(701L, vo.getNewRoomId());
        assertNull(vo.getNewPosition());
    }

    @Test
    void gatewayChildHistoryMustNotBeTreatedAsStorePosition() {
        DeviceBindRecordDO record = positionAction(1, null, 10L, "大堂");
        DeviceBindRecordRespVO vo = resp(null, 10L);
        DeviceBindRecordServiceImpl.decorateStorePositionBinding(record, vo, "GATEWAY", false, true);
        assertNull(vo.getNewPosition());
        assertNull(vo.getNewRoomLabel());
    }

    @Test
    void unauthorizedStoreMustNotLeakPosition() {
        DeviceBindRecordDO record = positionAction(1, null, 10L, "私有区域");
        DeviceBindRecordRespVO vo = resp(null, null);
        DeviceBindRecordServiceImpl.decorateStorePositionBinding(record, vo, "ROOM", false, false);
        assertNull(vo.getPosition());
        assertNull(vo.getNewPosition());
        assertNull(vo.getNewRoomLabel());
    }
}
