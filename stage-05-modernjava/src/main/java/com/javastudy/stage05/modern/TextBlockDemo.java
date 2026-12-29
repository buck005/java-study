package com.javastudy.stage05.modern;

import java.util.Map;

/**
 * 【本节目标】
 * 1. 掌握文本块（text block）的语法与缩进规则，知道「多余的缩进被谁吃掉」。
 * 2. 会用 \s 保住行尾空格、用行尾 \ 做续行、用 """ 内部自由写引号。
 * 3. 会用 String.formatted / formatted 占位符做模板。
 * 4. 亲眼对比「字符串拼接写 SQL / JSON」与「文本块」的可读性差距。
 *
 * 【阅读顺序】
 * basicSyntax -> indentationRule -> escaping -> template -> sqlAndJson
 *
 * 【观察点】
 * - 文本块以 """ 加换行开头，结束分隔符的位置决定「公共缩进」被剥离多少。
 * - 文本块仍然是 String，是编译期常量，可以放在注解里、可以当 SQL 常量。
 * - 结束分隔符单独一行时，内容末尾会多一个换行符。
 */
public class TextBlockDemo {

    public static void run() {
        System.out.println("[1] 基本语法");
        basicSyntax();
        System.out.println("[2] 缩进规则");
        indentationRule();
        System.out.println("[3] 转义、行尾空格与续行");
        escaping();
        System.out.println("[4] 模板与格式化");
        template();
        System.out.println("[5] SQL 与 JSON 两种写法对比");
        sqlAndJson();
    }

    private static void basicSyntax() {
        // 旧的拼接写法：换行、引号、缩进全靠手写，改一行要动好几处
        String oldStyle = "SELECT id, username\n"
                + "FROM `user`\n"
                + "WHERE city = '杭州'\n"
                + "ORDER BY id DESC;";
        System.out.println("  普通字符串拼接：");
        System.out.println("  [" + oldStyle + "]");

        // 文本块：所见即所得，不用写 \n，也不用转义引号
        String textBlock = """
                SELECT id, username
                FROM `user`
                WHERE city = '杭州'
                ORDER BY id DESC;""";
        System.out.println("  文本块（结束分隔符紧跟最后一行，因此末尾没有多余换行）：");
        System.out.println("  [" + textBlock + "]");
        System.out.println("  两者内容相等：" + oldStyle.equals(textBlock));
    }

    private static void indentationRule() {
        String block = """
                line1
                  line2
                line3
                """;
        System.out.println("  源码里每行都缩进了 16 格，为什么输出没有？");
        printWithMarker(block);

        // 规则：Java 会算出「所有非空行 + 结束分隔符所在列」的最小缩进，整体剥掉这么多。
        // 上面代码里最小缩进就是结束分隔符的 16 格，所以 line1/line3 前面 0 空格，line2 保留 2 个空格。
        String shifted = """
                    line1
                  line2
                line3
                """;
        System.out.println("  若某一行缩进更少，就以更少的为准（这里 line1 比最小缩进多 4 格）：");
        printWithMarker(shifted);

        System.out.println("  实用建议：把结束分隔符放在与内容左边界对齐的位置，代码和输出就都整齐了");
        System.out.println("  结束分隔符独占一行时，末尾会带一个 \\n；紧跟内容则不带");
        System.out.println("  末尾是否带换行：" + block.endsWith("\n"));
    }

    private static void printWithMarker(String text) {
        System.out.println("  ---- 内容开始 ----");
        text.lines().forEach(line -> System.out.println("  |" + line + "|"));
        System.out.println("  ---- 内容结束（行数 " + text.lines().count() + "）----");
    }

    private static void escaping() {
        String escapes = """
                双引号不需要转义：{"name": "张三"}
                反斜杠仍需转义：C:\\temp\\logs
                制表符：\t制表后的内容
                行尾空格用 \\s 保住：A\s\sB
                """;
        System.out.println(escapes);
        System.out.println("  \\s 的意义：编辑器/格式化工具经常自动清掉行尾空格，");
        System.out.println("  用 \\s（转义空格）既保住空格，又不会被 IDE 删除。");

        // 行尾反斜杠 = 续行：把下一行直接接到本行，不留换行符
        String continued = """
                这是一段很长的说明文字，\
                在源码里我换行了，但运行时它们在同一行。
                """;
        printWithMarker(continued);
    }

    private static void template() {
        // 文本块 + 占位符：适合固定格式的模板（SQL、JSON、报文）
        String apiTemplate = """
                {
                  "code": %d,
                  "message": "%s",
                  "data": {
                    "id": %d,
                    "username": "%s"
                  }
                }
                """;
        String body = apiTemplate.formatted(200, "成功", 1, "zhangsan");
        System.out.println(body);

        // 还可以用 String.format 先算好再拼，或用 Map 做简易模板替换（生产环境建议 Jackson 序列化）
        String named = """
                你好 %s，你本月完成了 %d 个订单，累计金额 %,.2f 元。
                """.formatted("张三", 12, 3456.789);
        System.out.println(named);

        Map<String, Object> data = Map.of("id", 7, "city", "杭州");
        System.out.println("  简易替换（生产别这么干，用 JSON 库）：");
        String replaced = """
                用户 %s 所在城市：%s
                """.formatted(data.get("id"), data.get("city"));
        System.out.println(replaced);
    }

    private static void sqlAndJson() {
        // 反面教材：SQL 塞在字符串拼接里，改一个字段要挪好几处引号
        long userId = 1001L;
        String oldSql = "SELECT o.id, o.order_no, o.total_amount"
                + " FROM orders o"
                + " JOIN order_item i ON i.order_id = o.id"
                + " WHERE o.user_id = " + userId
                + " AND o.deleted = 0"
                + " ORDER BY o.created_at DESC"
                + " LIMIT 10;";
        System.out.println("  拼接版 SQL：");
        System.out.println("  " + oldSql);

        // 文本块版：结构一眼可见，表连接与条件能分行排版
        String newSql = """
                SELECT o.id, o.order_no, o.total_amount
                FROM orders o
                JOIN order_item i ON i.order_id = o.id
                WHERE o.user_id = ?
                  AND o.deleted = 0
                ORDER BY o.created_at DESC
                LIMIT 10;""";
        System.out.println("  文本块版 SQL（注意用 ? 占位，交给 PreparedStatement，见阶段 6）：");
        System.out.println(newSql);

        // JSON 对比：嵌套层级越深，文本块优势越明显
        String oldJson = "{\"id\":1001,\"items\":[{\"productId\":7,\"quantity\":2}],\"total\":398.00}";
        String newJson = """
                {
                  "id": 1001,
                  "items": [
                    { "productId": 7, "quantity": 2 }
                  ],
                  "total": 398.00
                }""";
        System.out.println("  单行 JSON（拼接版）：" + oldJson);
        System.out.println("  文本块版 JSON：");
        System.out.println(newJson);

        System.out.println("  小结：文本块解决的是「多行字符串的可读性」，不解决转义注入问题；");
        System.out.println("  SQL 里该用 ? 占位符还是得用，别因为文本块好写就直接拼参数。");
    }
}
