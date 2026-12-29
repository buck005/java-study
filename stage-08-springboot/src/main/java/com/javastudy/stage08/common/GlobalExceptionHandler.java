package com.javastudy.stage08.common;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * 全局异常处理器：所有 Controller 抛出的异常，都在这里翻译成统一响应体。
 *
 * 【本节目标】
 * 1. 理解 @RestControllerAdvice 是怎么做到"不改 Controller 一行代码就统一处理异常"的。
 * 2. 分清 5 类异常：业务异常、@RequestBody 校验失败、@RequestParam 校验失败、JSON 解析失败、兜底异常。
 * 3. 养成"日志打全、响应给少"的安全习惯。
 *
 * 【阅读顺序】
 * 类注解 -> handleBizException -> handleMethodArgumentNotValid -> handleConstraintViolation
 * -> handleNotReadable -> handleUnexpected。
 *
 * 【观察点】
 * - @RestControllerAdvice = @ControllerAdvice + @ResponseBody：
 *   @ControllerAdvice 是"切面式的增强"，它会被注册成 DispatcherServlet 的 HandlerExceptionResolver，
 *   当 Controller 抛异常时，Spring 会找匹配的 @ExceptionHandler 方法来处理；
 *   @ResponseBody 让返回值走 Jackson 序列化而不是视图解析。
 *   等价的手写代码：每个 Controller 里 try-catch 再 return Result.fail(...)，重复且容易漏。
 *   前端对照：Express 里的 `app.use((err, req, res, next) => res.json(...))` 错误中间件。
 * - 方法匹配规则：按异常类型"最精确优先"（父类兜底放最后即可，Spring 会自己选最具体的那个）。
 * - ★ 只处理"未捕获"的异常：如果 Controller 或 Service 自己 try-catch 掉了，这里就收不到。
 * - ★ 兜底 Exception 里日志打全堆栈、响应只说"服务器内部错误"：
 *   堆栈里可能有表名、SQL、文件路径，属于敏感信息，不能返回给前端。
 * - HTTP 状态用 ResponseEntity 明确指定，而不是统一 200 + 业务 code：
 *   两者都能用，但明确的状态码对前端 axios/浏览器/网关更友好（axios 会走 catch）。
 *   本项目约定：业务失败 400、资源不存在 404、服务端异常 500、成功 200。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 日志门面：SLF4J，运行时由 Logback 实现（spring-boot-starter 自带） */
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 业务异常：由 service 主动抛出，属于"预期内的失败"，不需要堆栈，只要 warn 一行。
     * <p>
     * NOT_FOUND -> HTTP 404；其它（PARAM_ERROR 等）-> HTTP 400。
     */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Void>> handleBizException(BizException e) {
        // 业务异常不打堆栈（error 级别会触发告警噪声），但要留下 code 与文案便于排查
        log.warn("[业务异常] code={}, message={}", e.getErrorCode().getCode(), e.getMessage());
        HttpStatus status = e.getErrorCode() == ErrorCode.NOT_FOUND ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(Result.fail(e.getErrorCode(), e.getMessage()));
    }

    /**
     * @RequestBody + @Valid 校验失败时由 Spring MVC 抛出（MethodArgumentNotValid 即"方法参数不合法"）。
     * <p>
     * 一个请求可能同时错多个字段，所以要遍历 FieldError 拼成 "字段: 原因; 字段: 原因"。
     * 注意：BindingResult 里除了 FieldError 还有 ObjectError（类级别的 @AssertTrue 等），
     * 这里只取字段级错误，够用且对前端最友好。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Result<Void>> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        String detail = e.getBindingResult().getFieldErrors().stream()
                .map(this::formatFieldError)
                .collect(Collectors.joining("; "));
        log.warn("[参数校验失败] {}", detail);
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_ERROR, detail));
    }

    /**
     * 方法级校验失败：Controller 类上有 @Validated，且 @PathVariable/@RequestParam 上直接写了约束
     * （比如 @PathVariable @Min(1) Long id）时抛这个。
     * <p>
     * 它与 MethodArgumentNotValidException 的区别：
     * 前者是"参数本身的约束"（由方法校验代理抛出），后者是"对象内部字段的约束"（由 @Valid 触发）。
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Void>> handleConstraintViolation(ConstraintViolationException e) {
        String detail = e.getConstraintViolations().stream()
                .map(this::formatViolation)
                .collect(Collectors.joining("; "));
        log.warn("[参数校验失败] {}", detail);
        return ResponseEntity.badRequest().body(Result.fail(ErrorCode.PARAM_ERROR, detail));
    }

    /**
     * 请求体读不出来：JSON 语法错误、字段类型对不上（给 age 传了 "abc"）、
     * Content-Type 不是 application/json 等。
     * <p>
     * 注意不要把 e.getMessage() 原样返回：里面含 Jackson 的内部类名与字段路径，
     * 对用户没意义，还可能暴露内部结构。这里只给一句可操作的提示。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("[请求体解析失败] {}", e.getMessage());
        return ResponseEntity.badRequest()
                .body(Result.fail(ErrorCode.PARAM_ERROR, "请求体格式错误，请检查是否为合法 JSON 且字段类型正确"));
    }

    /**
     * 兜底：任何没被上面几个方法接住的异常都落在这里。
     * <p>
     * ★ 日志用 error 级别并打全堆栈（排查靠它），响应只给通用文案（安全靠它）。
     * ★ 不要在这里 return null 或返回 void：那会让客户端收到空响应甚至 200 空 body。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleUnexpected(Exception e) {
        log.error("[系统异常] 未预期的异常，请查看堆栈", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.fail(ErrorCode.SERVER_ERROR));
    }

    /** 把 FieldError 格式化成 "字段名: 错误提示" */
    private String formatFieldError(FieldError fieldError) {
        return fieldError.getField() + ": " + fieldError.getDefaultMessage();
    }

    /** 把约束违规格式化成 "属性路径: 错误提示"，路径形如 listUser.id */
    private String formatViolation(ConstraintViolation<?> violation) {
        return violation.getPropertyPath() + ": " + violation.getMessage();
    }
}
