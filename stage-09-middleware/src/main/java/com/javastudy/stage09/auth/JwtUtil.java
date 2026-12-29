package com.javastudy.stage09.auth;

import com.javastudy.stage09.model.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/**
 * JWT 工具：签发 token、校验并解析 token。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>用 jjwt 0.12.x 的<b>新 API</b> 生成/解析 token（{@code Jwts.builder()} 与
 *       {@code Jwts.parser().verifyWith(key)}），彻底告别网上大量的 0.9.x 旧写法。</li>
 *   <li>理解 JWT 的「无状态」本质：服务端不存 token，只靠签名验证「这串东西是我签发的、没被改过」。</li>
 *   <li>知道密钥为什么必须 ≥ 32 字节、为什么不能写死在代码里。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>本类 → 2. {@code auth/JwtAuthenticationFilter}（每个请求都来调 {@link #parseToken}）</li>
 *   <li>→ 3. {@code controller/AuthController}（登录成功时调 {@link #generateToken}）</li>
 *   <li>→ 4. {@code config/SecurityConfig}（把过滤器装进安全链）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>token 由三部分组成：{@code header.payload.signature}，用 base64url 编码，
 *       <b>payload 只是编码不是加密</b> —— 任何人粘贴到 jwt.io 都能看到用户名和角色，
 *       所以绝不能往里面放密码、手机号、身份证。</li>
 *   <li>签名保证了「改一个字符就验不过」：把 payload 里的 role 从 USER 改成 ADMIN，
 *       签名校验必然失败，这正是它比「前端存个 {username, role} 明文对象」安全的地方。</li>
 *   <li>前端对照：登录成功后把 token 存起来（内存 / localStorage），之后每次请求由
 *       axios 请求拦截器塞到 {@code Authorization: Bearer <token>}。</li>
 * </ul>
 */
@Component
public class JwtUtil {

    private static final Logger log = LoggerFactory.getLogger(JwtUtil.class);

    /** 自定义声明名：角色。key 短一点能省体积，这里为了可读性用完整单词 */
    private static final String CLAIM_ROLE = "role";

    /** 从 application.yml 的 app.jwt.secret 读取，生产环境应写成 ${JWT_SECRET} 从环境变量注入 */
    private final String secret;

    /** token 有效期（秒） */
    private final long expireSeconds;

    /** HS256 的签名密钥，由 secret 派生；因为要用 @Value 注入后再校验长度，所以不是 final */
    private SecretKey key;

    public JwtUtil(@Value("${app.jwt.secret}") String secret,
                   @Value("${app.jwt.expire-seconds:3600}") long expireSeconds) {
        this.secret = secret;
        this.expireSeconds = expireSeconds;
    }

    /**
     * 启动时就把密钥准备好，并做长度校验（fail fast：配置错了就别启动）。
     * HS256 要求密钥至少 256 位；短密钥能跑起来才是灾难 —— 等于把签名强度降到可被暴力猜解。
     */
    @PostConstruct
    void initKey() {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "app.jwt.secret 长度不足 32 字节（当前 " + bytes.length + " 字节），HS256 要求至少 256 位密钥");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        log.info("JWT 密钥初始化完成，token 有效期 {} 秒", expireSeconds);
    }

    /**
     * 签发 token。
     *
     * <p>jjwt 0.12.x 的写法（注意和老版本的区别）：
     * <ul>
     *   <li>0.9.x：{@code Jwts.builder().setSubject(...).signWith(SignatureAlgorithm.HS256, secretString)}</li>
     *   <li>0.12.x：{@code Jwts.builder().subject(...).signWith(key)}，算法由 key 长度自动推断</li>
     * </ul>
     *
     * @param username 登录名，放进标准声明 sub（subject）
     * @param role     角色，放进自定义声明 role
     */
    public String generateToken(String username, Role role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(username)
                .claim(CLAIM_ROLE, role.name())
                .issuedAt(Date.from(now))                                  // iat：签发时间
                .expiration(Date.from(now.plusSeconds(expireSeconds)))     // exp：过期时间，由 jjwt 自动校验
                .signWith(key)                                             // 用同一个 key 签名（HMAC-SHA256）
                .compact();
    }

    /**
     * 校验并解析 token。
     *
     * <p>0.12.x 的解析入口是 {@code Jwts.parser().verifyWith(key).build().parseSignedClaims(token)}，
     * 返回的 {@code Jws<Claims>} 里再取 {@code getPayload()}。
     * 老教程里的 {@code Jwts.parser().setSigningKey(...).parseClaimsJws(...)} 在 0.12 已被移除。
     *
     * @throws JwtException             签名不对、格式不对、已过期（ExpiredJwtException 是它的子类）
     * @throws IllegalArgumentException token 为 null 或空串
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 是否有效：内部吞掉所有 JWT 相关异常，只回 boolean。
     * 适合「分支判断」的场景；如果需要知道失败原因（过期 / 签名错），就用 {@link #parseToken} 并 catch。
     */
    public boolean isValid(String token) {
        try {
            parseToken(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("token 校验失败：{}", e.getMessage());
            return false;
        }
    }

    /** 给 TokenResponse 用，前端可据此提前刷新 token（本例只展示，不实现刷新） */
    public long getExpireSeconds() {
        return expireSeconds;
    }
}
