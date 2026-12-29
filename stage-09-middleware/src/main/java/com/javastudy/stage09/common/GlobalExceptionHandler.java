package com.javastudy.stage09.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * 全局异常处理：把「异常」翻译成「统一 JSON + 正确的 HTTP 状态码」。
 *
 * <p>【本节目标】</p>
 * <ul>
 *   <li>一个地方兜住所有异常，Controller 里不再写 try/catch 拼错误响应。</li>
 *   <li>让 401 / 403 / 429 / 503 各有明确出口，且<b>不把堆栈泄漏给前端</b>。</li>
 *   <li>专门处理 Redis 不可用：返回 503 + 一段「怎么启动 Redis」的引导文案。</li>
 * </ul>
 *
 * <p>【阅读顺序】</p>
 * <ol>
 *   <li>{@code common/Result} → 2. {@code common/BizException} → 3. 本类</li>
 *   <li>→ 4. {@code config/SecurityConfig}（过滤器层面的 401/403 由它自己的 EntryPoint 处理，
 *       因为异常处理切面只覆盖 Controller 内部抛出的异常）</li>
 * </ol>
 *
 * <p>【观察点】</p>
 * <ul>
 *   <li>处理器是「就近匹配」：异常类型越具体越优先，所以 {@code Exception} 兜底不会吞掉
 *       {@code BizException} 的分支。</li>
 *   <li>{@code AccessDeniedException} 必须在<b>这里</b>也处理一次：{@code @PreAuthorize}
 *       是在 Controller 方法调用时抛异常的，此时请求已经过了 Spring Security 的
 *       ExceptionTranslationFilter，不处理就会变成 500。</li>
 *   <li>日志里打完整堆栈、响应里只给一句话 —— 这是「对外友好、对内可查」的基本工程习惯。</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Redis 不可用时的统一引导文案：告诉用户怎么把中间件跑起来，而不是甩一个连接异常 */
    private static final String REDIS_GUIDE =
            "Redis 不可用，该功能暂时降级或不可用。启动方式：在 stage-09-middleware 目录执行 "
                    + "docker compose up -d，或用 brew install redis && brew services start redis，"
                    + "然后用 redis-cli ping 验证（应返回 PONG）。";

    /** 预期内的业务失败：原样使用异常里的 code */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Void>> handleBizException(BizException e) {
        log.warn("业务异常：code={}, message={}", e.getCode(), e.getMessage());
        return ResponseEntity.status(toHttpStatus(e.getCode()))
                .body(Result.error(e.getCode(), e.getMessage()));
    }

    /** 已登录但没权限（@PreAuthorize 不通过）：403，不要写成 401 —— 401 会让前端误以为要重新登录 */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Result<Void>> handleAccessDenied(AccessDeniedException e) {
        log.warn("权限不足：{}", e.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Result.error(403, "已登录但没有访问该资源的权限（需要相应的角色）"));
    }

    /** @Valid 校验失败：把所有字段错误拼成一句话返回，前端直接展示即可 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("；"));
        log.warn("参数校验失败：{}", message);
        return ResponseEntity.badRequest().body(Result.error(400, message));
    }

    /** Redis 连接失败（没有捕获降级的漏网之鱼）：503 + 引导文案 */
    @ExceptionHandler(RedisConnectionFailureException.class)
    public ResponseEntity<Result<Void>> handleRedisDown(RedisConnectionFailureException e) {
        log.warn("Redis 连接失败：{}", e.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Result.error(503, REDIS_GUIDE));
    }

    /** 真正的程序 bug：对外统一文案，对内打完整堆栈（堆栈绝不进响应体） */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnexpected(Exception e) {
        log.error("未预期的服务端异常", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.error(500, "服务器内部错误，请查看后台日志"));
    }

    /** 把业务 code 转成 HTTP 状态码；写了个不存在的状态码时退回 400，避免抛 IllegalArgumentException */
    private HttpStatus toHttpStatus(int code) {
        HttpStatus status = HttpStatus.resolve(code);
        return status == null ? HttpStatus.BAD_REQUEST : status;
    }
}
