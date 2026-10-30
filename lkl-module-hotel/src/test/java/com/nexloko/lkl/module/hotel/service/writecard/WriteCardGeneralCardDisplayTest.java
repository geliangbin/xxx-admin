package com.nexloko.lkl.module.hotel.service.writecard;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.GeneralCardReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.CardAnalysisRespVO;
import com.nexloko.lkl.module.hotel.service.writecard.dto.RoomAnalysisContextDTO;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.CARD_RECORD_VALID_TIME_REQUIRED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 制通卡有效期后端兜底及卡片分析楼栋展示回归测试。
 * 不依赖数据库或发卡器；真正的写卡读回仍需现场联调。
 */
class WriteCardGeneralCardDisplayTest {

    private final WriteCardServiceImpl service = new WriteCardServiceImpl();

    @Test
    void missingValidTimeRejectedBeforeAnyStoreOrCardOperation() {
        GeneralCardReqVO req = new GeneralCardReqVO();
        req.setStoreId(57L);
        req.setCardType("楼层卡");
        req.setCardNumber("00007B272B5A");
        req.setPermission("普通卡");
        req.setValidTimeStr("  ");

        ServiceException error = assertThrows(ServiceException.class, () -> service.generalCard(req));
        assertEquals(CARD_RECORD_VALID_TIME_REQUIRED.getCode(), error.getCode());
    }

    @Test
    void analyzedRoomUsesBuildingNameInsteadOfBusinessCode() {
        RoomAnalysisContextDTO context = new RoomAnalysisContextDTO();
        context.setBuildCode("180095");
        context.setBuildName("1栋");
        context.setFloorNumber("2");
        CardAnalysisRespVO result = new CardAnalysisRespVO();

        ReflectionTestUtils.invokeMethod(service, "fillRoomCardInfo", result, context);

        assertEquals("1栋", result.getCardBuild());
        assertEquals("2层", result.getCardFloor());
    }

    @Test
    void buildingNameNotGeneratedBusinessCodeShown() {
        assertEquals("1栋", format("1栋", true));
        assertEquals("1栋", format("1", true));
        assertEquals("北楼", format("北楼", true));
        assertEquals("A座", format("A座", true));
        assertEquals("180095", format("180095", false));
        assertNull(format(null, true));
    }

    private String format(String name, boolean appendUnit) {
        return ReflectionTestUtils.invokeMethod(service, "formatBuildDisplayName", name, appendUnit);
    }
}
