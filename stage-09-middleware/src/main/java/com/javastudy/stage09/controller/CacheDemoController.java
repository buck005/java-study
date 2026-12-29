package com.javastudy.stage09.controller;

import com.javastudy.stage09.cache.UserCacheService;
import com.javastudy.stage09.common.Result;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 缓存演示接口：读缓存、删缓存。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>用两个接口把 Cache-Aside 的「读」和「失效」跑一遍，看到缓存命中/未命中的差别。</li>
 *   <li>理解「更新数据库 → 删除缓存」这个顺序为什么不能颠倒。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code cache/UserCacheService} → 2. 本类</li>
 *   <li>→ 3. 用 curl 连续调用两次 GET，对比 {@code source} 字段</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>第一次 GET：{@code source=db}；第二次：{@code source=redis}；等 60 秒后再调：又变回 {@code db}（TTL 到期）。</li>
 *   <li>没装 Redis：{@code source=db-fallback}，接口依然 200 —— 降级策略生效。</li>
 *   <li>查不存在的用户会返回 404 且把空值写进缓存，连调两次日志里只会看到一次「回源」。</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/cache")
public class CacheDemoController {

    private final UserCacheService userCacheService;

    public CacheDemoController(UserCacheService userCacheService) {
        this.userCacheService = userCacheService;
    }

    /**
     * 走缓存查用户。
     *
     * <p>{@code GET /api/cache/users/admin}
     * <p>返回里带 {@code source}，用于直观区分「缓存命中 / 回源 / 降级」。
     */
    @GetMapping("/users/{username}")
    public Result<Map<String, Object>> getUser(@PathVariable String username) {
        UserCacheService.CachedUser cached = userCacheService.getUser(username);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("user", cached.user());
        data.put("source", cached.source());
        data.put("cacheKey", "cache:user:" + username);
        data.put("ttlSeconds", 60);
        return Result.ok(data);
    }

    /**
     * 删除缓存（缓存失效）。
     *
     * <p>{@code DELETE /api/cache/users/admin}
     * <p>真实业务里的顺序是：<b>更新数据库成功 → 删除缓存</b>。
     * 如果先删缓存再更新库，中间那段时间有并发读，会把旧值重新写回缓存，
     * 于是缓存长期是旧数据（这就是要「先写库、后删缓存」的原因）。
     * 本例没有修改数据的接口，所以只演示「删」这一步。
     */
    @DeleteMapping("/users/{username}")
    public Result<Map<String, Object>> evictUser(@PathVariable String username) {
        String note = userCacheService.evictUser(username);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("cacheKey", "cache:user:" + username);
        data.put("note", note);
        return Result.ok(data);
    }
}
