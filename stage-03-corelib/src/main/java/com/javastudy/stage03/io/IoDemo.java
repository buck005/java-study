package com.javastudy.stage03.io;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStreamWriter;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 【本节目标】
 * 1. 会用 File 做路径、存在性、大小、目录遍历等操作（它只是「路径的描述」，不负责读写内容）。
 * 2. 分清字节流（InputStream/OutputStream）与字符流（Reader/Writer），知道各自用在哪。
 * 3. 会用缓冲流 + 转换流处理文本，并显式指定编码，避免中文乱码。
 * 4. 会做对象序列化与反序列化，理解 serialVersionUID 与 transient。
 *
 * 【阅读顺序】
 * 1. {@link #fileBasics()}      File 常用操作
 * 2. {@link #byteStreamCopy()}  字节流复制文件
 * 3. {@link #charStream()}      字符流 + 缓冲流读写文本
 * 4. {@link #conversionStream()} 转换流指定编码
 * 5. {@link #serialization()}   对象序列化
 * 6. {@link #summary()}         IO 选型小结
 *
 * 【观察点】
 * - 字节流不关心内容，适合图片/压缩包/任何二进制；字符流会做编码转换，只适合文本。
 * - 所有示例文件都写在临时目录下的 javastudy-stage03，程序结束会打印路径且**不删除**，方便你自己去看。
 * - 对照 JS：Node 的 fs 是「异步 + Buffer」模型，Java 的 IO 是「阻塞 + 流」模型，装饰器套娃是它最显著的特征。
 */
public class IoDemo {

    /** 统一的工作目录：临时目录下的子目录，避免污染工程与用户目录。 */
    private static final Path BASE_DIR =
            Paths.get(System.getProperty("java.io.tmpdir"), "javastudy-stage03");

    public static void run() {
        try {
            Files.createDirectories(BASE_DIR);
        } catch (IOException ex) {
            System.out.println("创建工作目录失败，后续步骤跳过：" + ex.getMessage());
            return;
        }
        System.out.println("本节目录：" + BASE_DIR);

        fileBasics();
        byteStreamCopy();
        charStream();
        conversionStream();
        serialization();
        summary();
    }

    /** File 只是路径的抽象：能查元信息、能建删目录，但读写内容要交给流。 */
    private static void fileBasics() {
        System.out.println("\n---- 1. File 常用操作 ----");

        File dir = BASE_DIR.toFile();
        System.out.println("getName() = " + dir.getName());
        System.out.println("isDirectory() = " + dir.isDirectory() + "，exists() = " + dir.exists());

        File file = new File(dir, "javastudy-file-demo.txt");
        try {
            // createNewFile 返回 true 表示「本次真的创建了」，false 表示原来就存在
            boolean created = file.createNewFile();
            System.out.println("createNewFile() 返回 " + created + "（第二次运行为 false，说明文件已存在）");
            System.out.println("长度 = " + file.length() + " 字节（空文件是 0）");
        } catch (IOException ex) {
            System.out.println("创建文件失败：" + ex.getMessage());
            return;
        }

        System.out.println("getName()        = " + file.getName());
        System.out.println("getAbsolutePath()= " + file.getAbsolutePath());
        System.out.println("getParent()      = " + file.getParent());
        System.out.println("isFile()         = " + file.isFile() + "，canRead() = " + file.canRead());

        // 目录列表：listFiles 返回 null 表示「不是目录」或「没有权限」，不是空数组
        File[] children = dir.listFiles();
        System.out.println("目录下文件数量 = " + (children == null ? 0 : children.length));
        if (children != null) {
            for (File child : children) {
                System.out.println("  - " + child.getName() + " (" + child.length() + " 字节)");
            }
        }

        // delete 只删空目录；非空要用递归或 Files.walk 倒序删（见 NioDemo）
        System.out.println("注意：File.delete() 删非空目录会失败且只返回 false，不抛异常，很容易被忽略");
    }

    /**
     * 字节流：以 byte 为单位搬运，完全不理解内容，所以复制任何文件都不会坏。
     * 一定要配 Buffered 缓冲，否则一次 read 就是一次系统调用，慢到无法接受。
     */
    private static void byteStreamCopy() {
        System.out.println("\n---- 2. 字节流复制文件 ----");

        Path source = BASE_DIR.resolve("javastudy-byte.bin");
        Path target = BASE_DIR.resolve("javastudy-byte-copy.bin");

        // 先写一个 1KB 的二进制文件（内容是可打印的字节，方便肉眼核对）
        byte[] payload = new byte[1024];
        for (int i = 0; i < payload.length; i++) {
            payload[i] = (byte) ('A' + (i % 26));
        }
        try (FileOutputStream out = new FileOutputStream(source.toFile())) {
            out.write(payload);
        } catch (IOException ex) {
            System.out.println("写入失败：" + ex.getMessage());
            return;
        }

        // 标准复制：读一块、写一块，缓冲区 4KB；外层再套 Buffered 流减少系统调用
        int totalBytes = 0;
        try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(source.toFile()));
             BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(target.toFile()))) {
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);   // 必须写 read 个字节，而不是 buffer.length
                totalBytes += read;
            }
        } catch (IOException ex) {
            System.out.println("复制失败：" + ex.getMessage());
            return;
        }

        System.out.println("源文件大小 = " + source.toFile().length() + " 字节");
        System.out.println("实际读出并写入 = " + totalBytes + " 字节");
        System.out.println("目标文件大小 = " + target.toFile().length() + " 字节，两者一致说明没有丢字节");
        System.out.println("坑：out.write(buffer) 会把缓冲区尾部的多余字节也写进去，必须用 write(buffer, 0, read)");
    }

    /**
     * 字符流：面向文本，读写时会按字符集解码/编码。
     * 这里同时用 BufferedWriter / BufferedReader 包装，减少 IO 次数并支持按行读写。
     */
    private static void charStream() {
        System.out.println("\n---- 3. 字符流 + 缓冲流读写文本 ----");

        Path textFile = BASE_DIR.resolve("javastudy-text.txt");

        // 写：FileOutputStream -> OutputStreamWriter(指定编码) -> BufferedWriter
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(textFile.toFile()), StandardCharsets.UTF_8))) {
            writer.write("第一行：你好，Java IO");
            writer.newLine();   // 换行请用 newLine()，它按平台输出 \n 或 \r\n
            writer.write("第二行：中文不应该乱码");
            writer.newLine();
            writer.write("第三行：emoji 不写，保持输出可复现");
        } catch (IOException ex) {
            System.out.println("写入失败：" + ex.getMessage());
            return;
        }

        // 读：FileInputStream -> InputStreamReader(同一编码) -> BufferedReader
        int lineCount = 0;
        int charCount = 0;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(textFile.toFile()), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {   // 读到末尾返回 null，不是空串
                lineCount++;
                charCount += line.length();
                System.out.println("  第 " + lineCount + " 行：" + line);
            }
        } catch (IOException ex) {
            System.out.println("读取失败：" + ex.getMessage());
            return;
        }
        System.out.println("共 " + lineCount + " 行，" + charCount + " 个字符，文件大小 = "
                + textFile.toFile().length() + " 字节（UTF-8 下一个汉字 3 字节，所以字节数大于字符数）");
    }

    /**
     * 转换流 = 字节流 + 编码表。它是「字节」和「字符」之间的桥：
     * 不指定编码时用平台默认编码，换台机器就可能乱码，所以一定要显式传 Charset。
     */
    private static void conversionStream() {
        System.out.println("\n---- 4. 转换流指定编码 ----");

        Path gbkFile = BASE_DIR.resolve("javastudy-gbk.txt");
        String text = "编码转换演示";

        // 用 GBK 写出去
        try (OutputStreamWriter writer = new OutputStreamWriter(
                new FileOutputStream(gbkFile.toFile()), "GBK")) {
            writer.write(text);
        } catch (IOException ex) {
            System.out.println("写入失败：" + ex.getMessage());
            return;
        }

        System.out.println("原文 = " + text + "，长度 = " + text.length() + " 个字符");
        System.out.println("GBK 文件大小 = " + gbkFile.toFile().length() + " 字节（GBK 一个汉字 2 字节）");

        // 用正确编码读
        try (InputStreamReader reader = new InputStreamReader(
                new FileInputStream(gbkFile.toFile()), "GBK")) {
            char[] buffer = new char[64];
            int read = reader.read(buffer);
            System.out.println("按 GBK 读回来 = " + new String(buffer, 0, read));
        } catch (IOException ex) {
            System.out.println("读取失败：" + ex.getMessage());
        }

        // 用错误编码读 -> 乱码（字符数会变多，因为字节被重新组合）
        try (InputStreamReader reader = new InputStreamReader(
                new FileInputStream(gbkFile.toFile()), StandardCharsets.UTF_8)) {
            char[] buffer = new char[64];
            int read = reader.read(buffer);
            String wrong = new String(buffer, 0, read);
            System.out.println("按 UTF-8 读回来 = " + wrong + "（乱码，具体字形随终端而定）");
            System.out.println("长度 = " + wrong.length() + "，与原串长度 " + text.length() + " 不同");
        } catch (IOException ex) {
            System.out.println("读取失败：" + ex.getMessage());
        }

        System.out.println("结论：读写两端必须使用同一个编码；不确定时统一 UTF-8，并在代码里写死，别依赖默认值");
        System.out.println("对比例子：new FileReader(file) / new FileWriter(file) 用的就是平台默认编码，跨系统必踩坑");
    }

    /**
     * 序列化：把对象变成字节流，用于缓存、会话共享、RPC。
     * 要求类实现 Serializable（只是个标记接口），并显式声明 serialVersionUID：
     * 反序列化时 JVM 会比对两端的 serialVersionUID，不一致直接抛 InvalidClassException。
     */
    private static void serialization() {
        System.out.println("\n---- 5. 对象序列化与反序列化 ----");

        Path objectFile = BASE_DIR.resolve("javastudy-user.dat");
        User user = new User(1001L, "张三", "13800000000");

        // 序列化
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(objectFile.toFile()))) {
            out.writeObject(user);
        } catch (IOException ex) {
            System.out.println("序列化失败：" + ex.getMessage());
            return;
        }
        System.out.println("序列化前 = " + user);
        System.out.println("对象文件大小 = " + objectFile.toFile().length() + " 字节（含类描述信息，比字段本身大得多）");

        // 反序列化
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(objectFile.toFile()))) {
            Object read = in.readObject();
            User restored = (User) read;
            System.out.println("反序列化后 = " + restored);
            System.out.println("transient 字段 phone 不会被序列化，恢复后 = " + restored.getPhone());
            System.out.println("静态字段不属于对象状态，同样不会被序列化（本类没有静态字段，仅作说明）");
            System.out.println("内容是否一致（除 transient）? " + (restored.getId() == user.getId()
                    && restored.getName().equals(user.getName())));
        } catch (IOException | ClassNotFoundException ex) {
            System.out.println("反序列化失败：" + ex.getMessage());
        }

        System.out.println("serialVersionUID 的作用：类改了字段但 UID 不变，可以继续兼容旧数据；");
        System.out.println("不显式声明的话，JVM 会根据类结构自动算一个，改一个字段就变了，老数据直接反序列化失败");
        System.out.println("安全提醒：反序列化不可信数据有反序列化漏洞风险，现代项目多用 JSON（Jackson）替代 Java 原生序列化");
    }

    /** IO 选型小结：先判断「是不是文本」，再决定字节流还是字符流，最后套缓冲。 */
    private static void summary() {
        System.out.println("\n---- 6. IO 选型小结 ----");

        System.out.println("+------------------+-----------------------------+---------------------------+");
        System.out.println("| 场景             | 用什么                      | 注意                      |");
        System.out.println("+------------------+-----------------------------+---------------------------+");
        System.out.println("| 二进制/图片/压缩 | InputStream/OutputStream    | 必须配 Buffered，按块读写 |");
        System.out.println("| 文本文件         | Reader/Writer + Charset     | 显式指定 UTF-8            |");
        System.out.println("| 按行读写         | BufferedReader/Writer       | readLine 到末尾返回 null  |");
        System.out.println("| 编码转换         | InputStreamReader/Writer    | 桥接字节流与字符流        |");
        System.out.println("| 现代写法         | Files.newInputStream/Files  | 见 NioDemo，更短更安全    |");
        System.out.println("+------------------+-----------------------------+---------------------------+");

        System.out.println("本节目录（未删除，可自行查看）：" + BASE_DIR);
        System.out.println("目录结构：");
        File[] files = BASE_DIR.toFile().listFiles();
        if (files != null) {
            for (File file : files) {
                System.out.println("  " + file.getName() + "  " + file.length() + " 字节");
            }
        }
    }

    /** 可序列化的用户对象：注意 serialVersionUID 与 transient。 */
    static final class User implements Serializable {
        private static final long serialVersionUID = 20261229L;

        private final long id;
        private final String name;
        /** transient：不参与序列化，反序列化后会是 null。适合手机号、密码这类敏感或可推导的字段。 */
        private final transient String phone;

        User(long id, String name, String phone) {
            this.id = id;
            this.name = name;
            this.phone = phone;
        }

        long getId() {
            return id;
        }

        String getName() {
            return name;
        }

        String getPhone() {
            return phone;
        }

        @Override
        public String toString() {
            return "User{id=" + id + ", name='" + name + "', phone='" + phone + "'}";
        }
    }
}
