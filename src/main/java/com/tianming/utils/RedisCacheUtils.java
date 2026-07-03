package com.tianming.utils;

import com.tianming.pojo.EmpQueryParam;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Redis缓存工具类
 * 统一管理缓存Key的生成和缓存清理
 */
@Slf4j
@Component
public class RedisCacheUtils {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    // ==================== 员工模块缓存Key ====================

    /**
     * 生成员工分页查询的缓存Key
     */
    public String buildEmpPageKey(EmpQueryParam param) {
        StringBuilder sb = new StringBuilder("emp:page:");
        sb.append(param.getPage()).append(":");
        sb.append(param.getPageSize()).append(":");
        sb.append(param.getName() == null ? "" : param.getName()).append(":");
        sb.append(param.getGender() == null ? 0 : param.getGender()).append(":");
        sb.append(param.getBegin() == null ? "" : param.getBegin()).append(":");
        sb.append(param.getEnd() == null ? "" : param.getEnd());
        return sb.toString();
    }

    /**
     * 生成员工详情查询的缓存Key
     */
    public String buildEmpDetailKey(Integer empId) {
        return "emp:detail:" + empId;
    }

    /**
     * 生成员工全量列表的缓存Key
     */
    public String buildEmpMasterListKey() {
        return "emp:masterlist";
    }

    // ==================== 部门模块缓存Key ====================

    /**
     * 生成部门详情查询的缓存Key
     */
    public String buildDeptDetailKey(Integer deptId) {
        return "dept:" + deptId;
    }

    // ==================== 通用缓存清理 ====================

    /**
     * 清除所有员工相关的缓存（以 emp: 开头的key）
     */
    public void clearEmpCache() {
        clearCacheByPattern("emp:*");
    }

    /**
     * 清除所有部门相关的缓存（以 dept: 开头的key）
     */
    public void clearDeptCache() {
        clearCacheByPattern("dept:*");
    }

    /**
     * 根据Key前缀模式批量删除缓存
     * @param pattern 匹配模式，如 "emp:*"
     */
    public void clearCacheByPattern(String pattern) {
        try {
            Set<String> keys = stringRedisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                stringRedisTemplate.delete(keys);
                log.info("清除缓存，匹配模式: {}，共{}个key", pattern, keys.size());
            } else {
                log.debug("未找到匹配的缓存key，pattern: {}", pattern);
            }
        } catch (Exception e) {
            log.warn("清除缓存失败，pattern: {}，错误: {}", pattern, e.getMessage());
        }
    }

    /**
     * 删除单个缓存Key
     */
    public void clearCache(String key) {
        try {
            Boolean deleted = stringRedisTemplate.delete(key);
            if (Boolean.TRUE.equals(deleted)) {
                log.info("清除缓存，key: {}", key);
            }
        } catch (Exception e) {
            log.warn("清除缓存失败，key: {}，错误: {}", key, e.getMessage());
        }
    }
}