package com.nexloko.lkl.module.hotel.job.cardrecord;

import com.nexloko.lkl.framework.quartz.core.handler.JobHandler;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.service.cardrecord.CardRecordService;
import com.nexloko.lkl.module.hotel.util.CardExpiryTime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;

/**
 * 房卡有效期状态刷新任务。
 *
 * <p>业务规则：</p>
 * <ul>
 *     <li>卡片是否过期由 h_card_record.validTime 决定，不按“多久没有刷卡”判断；</li>
 *     <li>只处理 status=1(生效中) 且 validTime &lt;= 当前时间的记录；</li>
 *     <li>仅执行 1(生效中) -> 0(已过期)，不覆盖已重制/已失效/失败/待确认状态；</li>
 *     <li>任务使用 @TenantIgnore，全局扫描所有门店，更新条件仍受 status + validTime 严格约束。</li>
 * </ul>
 *
 * <p>后台【基础设施 -> 定时任务】建议配置：</p>
 * <ul>
 *     <li>处理器 Bean：cardRecordExpireJob</li>
 *     <li>Cron：0 0/1 * * * ?（每分钟一次）</li>
 *     <li>参数：留空</li>
 * </ul>
 */
@Slf4j
@Component("cardRecordExpireJob")
public class CardRecordExpireJob implements JobHandler {

    @Resource
    private CardRecordService cardRecordService;

    @Override
    @TenantIgnore
    public String execute(String param) {
        LocalDateTime now = CardExpiryTime.now();
        int updated = cardRecordService.expireEffectiveCards(now);
        String result = String.format("卡片过期状态刷新完成：已更新 %s 张卡，截止时间=%s", updated, now);
        log.info("[CardRecordExpireJob]{}", result);
        return result;
    }
}
