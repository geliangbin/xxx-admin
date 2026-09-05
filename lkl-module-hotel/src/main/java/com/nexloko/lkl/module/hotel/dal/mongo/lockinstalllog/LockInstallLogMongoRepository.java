package com.nexloko.lkl.module.hotel.dal.mongo.lockinstalllog;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.dal.dataobject.lockinstalllog.LockInstallLogDO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
@Slf4j
public class LockInstallLogMongoRepository {

    @Resource
    private MongoTemplate mongoTemplate;

    public void insert(LockInstallLogDO logDO) {
        if (logDO.getCreateTime() == null) {
            logDO.setCreateTime(LocalDateTime.now());
        }
        mongoTemplate.insert(logDO);
    }

    public PageResult<LockInstallLogDO> selectPage(Long storeId, String deviceMac,
        String roomNickNum, String operatorNickname,
        LocalDateTime[] createTime) {

        Query query = new Query();
        Criteria criteria = new Criteria();

        if (storeId != null) {
            criteria.and("storeId").is(storeId);
        }
        if (StrUtil.isNotBlank(deviceMac)) {
            criteria.and("deviceMac").regex(deviceMac, "i");
        }
        if (StrUtil.isNotBlank(roomNickNum)) {
            criteria.and("roomNickNum").regex(roomNickNum, "i");
        }
        if (StrUtil.isNotBlank(operatorNickname)) {
            criteria.and("operatorNickname").regex(operatorNickname, "i");
        }
        if (createTime != null && createTime.length == 2) {
            criteria.and("createTime").gte(createTime[0]).lte(createTime[1]);
        }

        query.addCriteria(criteria);

        long total = mongoTemplate.count(query, LockInstallLogDO.class);

        query.with(Sort.by(Sort.Order.desc("_id")));
        query.skip(0).limit(1000);

        List<LockInstallLogDO> list = mongoTemplate.find(query, LockInstallLogDO.class);

        return new PageResult<>(list, total);
    }

    /**
     * 按门店查询每个门锁 MAC 的最新一条安装日志。
     *
     * <p>实现方式：先按 createTime 倒序拉取该门店的日志，再在 Java 端按 MAC 分组保留首条（即最新）。
     * 同一个 MAC 可能因为重新调试产生多条日志，汇总时只认最新一条。</p>
     *
     * @param storeId 门店ID
     * @return key 为归一化后的大写 MAC，value 为该 MAC 最新一条安装日志
     */
    public Map<String, LockInstallLogDO> selectLatestByStoreIdGroupByMac(Long storeId) {
        if (storeId == null) {
            return Collections.emptyMap();
        }

        Query query = new Query();
        query.addCriteria(Criteria.where("storeId").is(storeId));
        query.with(Sort.by(Sort.Order.desc("createTime"), Sort.Order.desc("_id")));
        query.limit(5000);

        List<LockInstallLogDO> list = mongoTemplate.find(query, LockInstallLogDO.class);

        Map<String, LockInstallLogDO> map = new LinkedHashMap<>();
        for (LockInstallLogDO logDO : list) {
            String mac = logDO.getDeviceMac();
            if (StrUtil.isBlank(mac)) {
                continue;
            }
            String key = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
            if (!map.containsKey(key)) {
                map.put(key, logDO);
            }
        }
        return map;
    }
}