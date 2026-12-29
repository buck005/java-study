package com.javastudy.stage03.datetime;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Month;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.text.SimpleDateFormat;

/**
 * 【本节目标】
 * 1. 熟悉 java.time 三兄弟：LocalDate / LocalTime / LocalDateTime（不带时区）。
 * 2. 分清 Instant（时间轴上的时刻）与 LocalDateTime（墙上时钟），知道时间戳怎么互转。
 * 3. 会用 Duration（按时长）与 Period（按日期）计算差值。
 * 4. 会用 DateTimeFormatter 做格式化和解析，明白它为什么线程安全。
 * 5. 看懂老的 Date + SimpleDateFormat 有什么问题（只要求看懂老代码，不要求新写）。
 *
 * 【阅读顺序】
 * 1. {@link #localDateTime()}  —— 无时区的日期时间
 * 2. {@link #instantAndEpoch()} —— 时间戳与 Instant
 * 3. {@link #durationAndPeriod()} —— 两个「时长」的区别
 * 4. {@link #formatter()} —— 格式化与解析
 * 5. {@link #zoned()} —— 时区
 * 6. {@link #legacyDate()} —— 与 Date/SimpleDateFormat 的对比
 *
 * 【观察点】
 * - 所有 java.time 对象都是不可变的，`plusDays` 返回新对象，原对象不变（和 String 一样）。
 * - 打印的「今天」依赖运行时的系统时钟，日期那一行每天都会变，这是唯一非固定的输出。
 * - JS 的 Date 是可变对象且内部就是一个时间戳，缺乏「本地日期」概念，这是 Java java.time 更细的地方。
 */
public class DateTimeDemo {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void run() {
        localDateTime();
        instantAndEpoch();
        durationAndPeriod();
        formatter();
        zoned();
        legacyDate();
    }

    /** LocalDate 只有年月日，LocalTime 只有时分秒，LocalDateTime 是两者组合，它们都不带时区。 */
    private static void localDateTime() {
        System.out.println("---- 1. LocalDate / LocalTime / LocalDateTime ----");

        LocalDate today = LocalDate.of(2026, 12, 29);
        LocalTime time = LocalTime.of(9, 30, 15);
        LocalDateTime dateTime = LocalDateTime.of(today, time);

        System.out.println("LocalDate       = " + today);
        System.out.println("LocalTime       = " + time);
        System.out.println("LocalDateTime   = " + dateTime);
        System.out.println("从系统时钟拿今天 LocalDate.now() = " + LocalDate.now() + "（这行每天都不同）");

        // 取值：月份用 getMonth()/getMonthValue() 区分枚举与数字
        System.out.println("年 " + today.getYear() + "，月 " + today.getMonthValue()
                + "（" + today.getMonth() + "），日 " + today.getDayOfMonth());
        System.out.println("星期 " + today.getDayOfWeek() + "，一年中第 " + today.getDayOfYear() + " 天");

        // 运算方法都返回新对象，原对象不变 —— 这是最容易写错的地方
        LocalDate nextWeek = today.plusWeeks(1);
        System.out.println("today.plusWeeks(1) = " + nextWeek + "，today 仍是 " + today);
        System.out.println("today.plusMonths(1).minusDays(1) = " + today.plusMonths(1).minusDays(1) + "  -> 链式调用");
        System.out.println("today.withDayOfMonth(1) = " + today.withDayOfMonth(1) + "  -> with 系列是「改成」");
        System.out.println("today.lengthOfMonth() = " + today.lengthOfMonth() + "（12 月有 31 天）");

        // 闰年、月末这类边界 java.time 已经处理好，不用自己写判断
        LocalDate leapDay = LocalDate.of(2024, Month.FEBRUARY, 29);
        System.out.println("2024-02-29 是闰日，plusYears(1) = " + leapDay.plusYears(1) + "（自动修正为 28 号）");

        // 比较：isBefore/isAfter/compareTo，不要用 equals 判断大小
        System.out.println("2026-01-01 是否早于 today ? " + LocalDate.of(2026, 1, 1).isBefore(today));
        System.out.println("两个日期相差天数（ChronoUnit）: " + ChronoUnit.DAYS.between(LocalDate.of(2026, 1, 1), today));
    }

    /**
     * Instant 表示时间轴上的一个点（UTC），是机器视角；
     * LocalDateTime 表示墙上时钟（没有时区），是人视角。
     * 两者必须借助时区才能互转，这是绝大多数时区 bug 的根源。
     */
    private static void instantAndEpoch() {
        System.out.println("\n---- 2. Instant 与时间戳 ----");

        // 固定一个时刻，保证输出可复现；真实业务用 Instant.now()
        Instant instant = Instant.ofEpochSecond(1_790_000_000L);
        System.out.println("Instant（UTC）        = " + instant);
        System.out.println("epochSecond           = " + instant.getEpochSecond());
        System.out.println("epochMilli            = " + instant.toEpochMilli() + "  -> 等价于 JS 的 Date.now()");

        // 前端传来的 13 位毫秒时间戳，落库/传输时通常用它
        long ts = 1_790_000_000_000L;
        System.out.println("ofEpochMilli(" + ts + ") = " + Instant.ofEpochMilli(ts));

        // Instant -> 本地时间必须给时区，否则无从得知「墙上几点」
        ZonedDateTime beijing = instant.atZone(ZoneId.of("Asia/Shanghai"));
        ZonedDateTime utc = instant.atZone(ZoneOffset.UTC);
        System.out.println("同一时刻在 Asia/Shanghai = " + beijing);
        System.out.println("同一时刻在 UTC          = " + utc + "  -> 相差 8 小时，但它们是同一个瞬间");

        // LocalDateTime -> Instant 也要给时区
        LocalDateTime local = LocalDateTime.of(2026, 12, 29, 9, 30);
        Instant fromLocal = local.atZone(ZoneId.of("Asia/Shanghai")).toInstant();
        System.out.println("2026-12-29 09:30(上海) 对应的 Instant = " + fromLocal);
        System.out.println("反向转回来 = " + LocalDateTime.ofInstant(fromLocal, ZoneId.of("Asia/Shanghai")));

        System.out.println("Instant.now() 的值每次不同，示例里故意用固定时间戳保证输出可复现");

        // Instant 本身没有「年月日」的概念，别对它调用 getYear，编译不过
        System.out.println("Instant 只适合「排序、计算间隔、存库」，展示给用户前一定转成带时区的类型");
    }

    /** Duration 以「秒 + 纳秒」计量（时间量），Period 以「年月日」计量（日期量）。 */
    private static void durationAndPeriod() {
        System.out.println("\n---- 3. Duration 与 Period ----");

        LocalDateTime start = LocalDateTime.of(2026, 1, 1, 8, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 3, 15, 20, 30, 0);
        Duration duration = Duration.between(start, end);
        System.out.println("Duration.between = " + duration + "（PT 开头、H/M 结尾，表示多少小时多少分钟）");
        System.out.println("  toDays=" + duration.toDays() + "，toHours=" + duration.toHours()
                + "，toMinutes=" + duration.toMinutes());
        System.out.println("  拆开看：" + duration.toDaysPart() + " 天 " + duration.toHoursPart() + " 小时 "
                + duration.toMinutesPart() + " 分 " + duration.toSecondsPart() + " 秒");

        // Duration 用在「耗时统计」场景，比如接口计时
        Instant begin = Instant.ofEpochSecond(1_790_000_000L);
        Instant finish = Instant.ofEpochSecond(1_790_000_125L);
        System.out.println("接口耗时 = " + Duration.between(begin, finish).toMillis() + " ms");

        Period period = Period.between(start.toLocalDate(), end.toLocalDate());
        System.out.println("Period.between = " + period + " -> " + period.getYears() + " 年 "
                + period.getMonths() + " 月 " + period.getDays() + " 天");

        // 关键差异：一个月到底几天？Period 记「几个月」，Duration 只认秒
        LocalDate jan31 = LocalDate.of(2026, 1, 31);
        LocalDate feb28 = LocalDate.of(2026, 2, 28);
        System.out.println("1 月 31 日到 2 月 28 日：Period = " + Period.between(jan31, feb28)
                + "，Duration.toDays = " + Duration.between(jan31.atStartOfDay(), feb28.atStartOfDay()).toDays());
        System.out.println("所以：算「过了几天」用 Duration/ChronoUnit，算「几岁几个月」用 Period");

        System.out.println("ChronoUnit.DAYS.between 是最直观的天数算法: "
                + ChronoUnit.DAYS.between(jan31, feb28) + " 天");
        System.out.println("Duration.ofHours(2).plusMinutes(30) = " + Duration.ofHours(2).plusMinutes(30));
    }

    /**
     * DateTimeFormatter 是不可变且线程安全的（对比 SimpleDateFormat 的线程不安全），
     * 可以放心定义成 static final 常量复用。
     */
    private static void formatter() {
        System.out.println("\n---- 4. DateTimeFormatter 格式化与解析 ----");

        LocalDateTime dateTime = LocalDateTime.of(2026, 12, 29, 9, 5, 3);
        System.out.println("ISO 默认格式 toString() = " + dateTime);
        System.out.println("自定义 yyyy-MM-dd HH:mm:ss = " + dateTime.format(FMT));

        // 预置常量够用就别自己写 pattern
        System.out.println("ISO_LOCAL_DATE   = " + dateTime.format(DateTimeFormatter.ISO_LOCAL_DATE));
        System.out.println("中文日期          = " + dateTime.format(DateTimeFormatter.ofPattern("yyyy 年 M 月 d 日 HH 时 mm 分")));

        // 解析：字符串 -> 对象，格式必须严格匹配，多一个空格都可能抛异常
        LocalDateTime parsed = LocalDateTime.parse("2026-12-29 09:05:03", FMT);
        System.out.println("解析结果 = " + parsed + "，是否与原值相等 ? " + parsed.equals(dateTime));

        try {
            LocalDateTime.parse("2026/12/29 09:05:03", FMT);
        } catch (DateTimeParseException ex) {
            System.out.println("格式不匹配 -> DateTimeParseException（业务里要转成参数校验错误）");
        }

        // 注意 yyyy 是「年」，YYYY 是「周所属年」；跨年那一周用 YYYY 会得到上一年的年份
        LocalDate newYearEve = LocalDate.of(2026, 12, 31);
        System.out.println("2026-12-31 用 yyyy = " + newYearEve.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        System.out.println("2026-12-31 用 YYYY = " + newYearEve.format(DateTimeFormatter.ofPattern("YYYY-MM-dd")) + "（周所属年，可能是 2027）");
    }

    /** 时区：ZonedDateTime = LocalDateTime + ZoneId + 偏移量，跨时区业务（出海、定时任务）必须用它。 */
    private static void zoned() {
        System.out.println("\n---- 5. 时区 ZonedDateTime ----");

        LocalDateTime local = LocalDateTime.of(2026, 12, 29, 9, 0);
        ZonedDateTime shanghai = local.atZone(ZoneId.of("Asia/Shanghai"));
        ZonedDateTime tokyo = shanghai.withZoneSameInstant(ZoneId.of("Asia/Tokyo"));
        ZonedDateTime london = shanghai.withZoneSameInstant(ZoneId.of("Europe/London"));
        System.out.println("上海 = " + shanghai);
        System.out.println("东京（同一瞬间）= " + tokyo);
        System.out.println("伦敦（同一瞬间）= " + london + "（12 月是冬令时，UTC+0）");

        System.out.println("系统默认时区 = " + ZoneId.systemDefault());
        System.out.println("可用时区数量 = " + ZoneId.getAvailableZoneIds().size() + "，业务里请用 IANA 名如 Asia/Shanghai，别用 GMT+8");

        // 夏令时切换是真实存在的坑：伦敦 2026-03-29 01:30 这一天不存在
        ZonedDateTime beforeDst = ZonedDateTime.of(2026, 3, 29, 0, 30, 0, 0, ZoneId.of("Europe/London"));
        System.out.println("伦敦 2026-03-29 00:30 加 1 小时 = " + beforeDst.plusHours(1) + "（自动跳过 01:30 这个不存在的时刻）");

        // 从带时区转回不带时区的类型，用 toLocalXxx
        System.out.println("shanghai.toLocalDateTime() = " + shanghai.toLocalDateTime());
        System.out.println("时区偏移 = " + shanghai.getOffset());
    }

    /**
     * 老代码里到处是 Date + SimpleDateFormat。这里只演示它的问题，不鼓励新写：
     * 1. Date 的很多方法（getYear、getMonth）早已废弃，月份从 0 开始；
     * 2. SimpleDateFormat 内部有可变的 Calendar 字段，多线程共享会解析出错乱结果；
     * 3. Date 的 toString 依赖 JVM 默认时区，同一毫秒在不同机器上打印不同。
     */
    private static void legacyDate() {
        System.out.println("\n---- 6. 旧 API 对比：Date 与 SimpleDateFormat ----");

        Date date = new Date(1_790_000_000_000L);
        System.out.println("new Date(毫秒) 的 toString 依赖默认时区 = " + date);
        System.out.println("getTime() 才是底层毫秒值 = " + date.getTime() + "，与 Instant 可以直接互转");

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        System.out.println("SimpleDateFormat 格式化 = " + sdf.format(date));
        System.out.println("与 java.time 互转：date.toInstant() = " + date.toInstant());

        Date back = Date.from(Instant.ofEpochMilli(date.getTime()));
        System.out.println("Date.from(instant) = " + back.getTime() + "（毫秒值一致）");

        System.out.println("SimpleDateFormat 的问题（重点看注释，示例只做单线程演示）：");
        System.out.println("  1) 非线程安全：format/parse 会写内部 Calendar，多线程共享同一个实例会串数据");
        System.out.println("     旧代码里常见写法是每次 new，或放进 ThreadLocal —— 都说明它不该共享");
        System.out.println("  2) 月份从 0 开始：new Date(2026-1900, 0, 1) 才是 2026 年 1 月");
        System.out.println("  3) 可变对象：setTime 会改自己，作为 Map key 或共享字段都很危险");
        System.out.println("替代方案：新代码统一用 java.time，只有对接老接口时才在边界处转换");
    }
}
