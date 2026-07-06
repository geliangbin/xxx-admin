package com.nexloko.lkl.framework.mybatis.core.handler;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 通用参数填充实现类
 *
 * 当前规则：
 * 1. 新增时，createTime 为空，则填充当前时间；
 * 2. 新增时，updateTime 为空，则填充当前时间；
 * 3. 新增时，只要能拿到 username，强制填充 creator 为 username；
 * 4. 新增时，只要能拿到 username，强制填充 updater 为 username；
 * 5. 更新时，强制刷新 updateTime；
 * 6. 更新时，只要能拿到 username，强制填充 updater 为 username；
 * 7. 不再使用 userId 填充 creator / updater；
 * 8. 不再使用 nickname 填充 creator / updater；
 * 9. 如果当前线程拿不到真实 username，则不填充 creator / updater。
 *
 * @author hexiaowu
 */
@Slf4j
public class DefaultDBFieldHandler implements MetaObjectHandler {

    @Override
    @SuppressWarnings("PatternVariableCanBeUsed")
    public void insertFill(MetaObject metaObject) {
        if (Objects.isNull(metaObject) || !(metaObject.getOriginalObject() instanceof BaseDO)) {
            return;
        }

        BaseDO baseDO = (BaseDO) metaObject.getOriginalObject();

        LocalDateTime current = LocalDateTime.now();

        // 创建时间为空，则以当前时间为创建时间
        if (Objects.isNull(baseDO.getCreateTime())) {
            baseDO.setCreateTime(current);
        }

        // 更新时间为空，则以当前时间为更新时间
        if (Objects.isNull(baseDO.getUpdateTime())) {
            baseDO.setUpdateTime(current);
        }

        // 当前登录用户真实用户名：system_users.username
        String username = SecurityFrameworkUtils.getLoginUsername();

        if (StrUtil.isBlank(username)) {
            //log.warn("[insertFill][当前线程未获取到登录用户 username，不填充 creator/updater]");
            return;
        }

        /*
         * 重点：
         * 这里不要再判断 creator / updater 是否为空。
         *
         * 因为业务代码里可能提前塞了 nickname，例如：
         * 1. 耐克斯
         * 2. 渝中区
         * 3. 门店名称
         *
         * 现在你的要求是 creator / updater 必须是 username，
         * 所以这里直接强制覆盖。
         */
        baseDO.setCreator(username);
        baseDO.setUpdater(username);

       // log.debug("[insertFill][自动填充 creator/updater 为 username({})]", username);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        if (Objects.isNull(metaObject)) {
            return;
        }

        // 更新时强制刷新 updateTime
        setFieldValByName("updateTime", LocalDateTime.now(), metaObject);

        // 当前登录用户真实用户名：system_users.username
        String username = SecurityFrameworkUtils.getLoginUsername();

        if (StrUtil.isBlank(username)) {
          //  log.warn("[updateFill][当前线程未获取到登录用户 username，不填充 updater]");
            return;
        }

        /*
         * 重点：
         * 更新时也不要判断 updater 是否为空。
         * 只要当前登录用户 username 存在，就强制覆盖 updater。
         */
        setFieldValByName("updater", username, metaObject);

        //log.debug("[updateFill][自动填充 updater 为 username({})]", username);
    }

}
