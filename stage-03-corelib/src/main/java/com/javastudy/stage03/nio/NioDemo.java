package com.javastudy.stage03.nio;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * 【本节目标】
 * 1. 用 NIO.2（Path / Files）替代 File，写更短、异常更明确的文件代码。
 * 2. 掌握 Files.readString / writeString / lines / walk / copy / move / delete 等高频 API。
 * 3. 亲手操作一次 Channel + ByteBuffer，把 flip / clear 这两个最容易搞混的方法弄清楚。
 * 4. 理解 NIO 的价值：缓冲区 + 通道 + 非阻塞（为 Netty / Tomcat 打底）。
 *
 * 【阅读顺序】
 * 1. {@link #pathBasics()}        Path 与 Paths
 * 2. {@link #readWriteString()}   Files 读写文本
 * 3. {@link #walkDirectory()}     Files.walk 遍历
 * 4. {@link #copyMoveDelete()}    Files.copy / move / delete
 * 5. {@link #channelAndBuffer()}  Channel + ByteBuffer
 * 6. {@link #compareWithIo()}     NIO 与传统 IO 的取舍
 *
 * 【观察点】
 * - 打印出来的路径里，本机临时目录的部分会因操作系统不同而不同，其余层级固定。
 * - ByteBuffer 的 position / limit / capacity 三个值会在每一步变化，这是理解 NIO 的关键。
 * - 对照 Node：Node 的 Buffer 与这里的 ByteBuffer 概念接近，但 Node 是事件循环驱动，Java NIO 靠 Selector。
 */
public class NioDemo {

    private static final Path BASE_DIR =
            Paths.get(System.getProperty("java.io.tmpdir"), "javastudy-stage03");

    public static void run() {
        try {
            Files.createDirectories(BASE_DIR);
        } catch (IOException ex) {
            System.out.println("创建工作目录失败，后续步骤跳过：" + ex.getMessage());
            return;
        }

        pathBasics();
        readWriteString();
        walkDirectory();
        copyMoveDelete();
        channelAndBuffer();
        compareWithIo();
    }

    /** Path 是「路径对象」，不可变、可拼接；Paths.get / Path.of 是创建入口。 */
    private static void pathBasics() {
        System.out.println("---- 1. Path 与 Paths ----");

        Path docs = BASE_DIR.resolve("nio-docs");
        System.out.println("resolve 拼接 = " + docs);
        System.out.println("getFileName() = " + docs.getFileName());
        System.out.println("getParent()   = " + docs.getParent());
        System.out.println("isAbsolute()  = " + docs.isAbsolute());

        Path nested = docs.resolve("2026").resolve("report.txt");
        System.out.println("多级 resolve = " + nested);
        // relativize 求相对路径，normalize 去掉 . 与 ..
        System.out.println("relative to BASE_DIR = " + BASE_DIR.relativize(nested));
        System.out.println("normalize 后 = " + docs.resolve("../nio-docs/2026/report.txt").normalize());
        System.out.println("toAbsolutePath() = " + nested.toAbsolutePath());
        System.out.println("endsWith(\"report.txt\") = " + nested.endsWith("report.txt"));

        System.out.println("对照 File：new File(dir, name) 也能拼路径，但 Path 不可变、支持流式、且区分大小写语义更清晰");
    }

    /** Files 是工具类：一行完成读写，编码显式传入，异常统一是 IOException。 */
    private static void readWriteString() {
        System.out.println("\n---- 2. Files.readString / writeString ----");

        Path file = BASE_DIR.resolve("nio-hello.txt");
        String content = "第一行：NIO 写文件\n第二行：中文正常\n第三行：end";

        try {
            // 默认是 CREATE + TRUNCATE_EXISTING + WRITE，写之前会自动清空旧内容
            Files.writeString(file, content, StandardCharsets.UTF_8);
            System.out.println("写入完成，文件大小 = " + Files.size(file) + " 字节");

            String back = Files.readString(file, StandardCharsets.UTF_8);
            System.out.println("读回内容是否一致 ? " + back.equals(content));
            System.out.println("readAllLines = " + Files.readAllLines(file, StandardCharsets.UTF_8));

            // lines() 返回 Stream，大文件按行懒加载，不会一次读进内存（Stream 也要关闭）
            try (Stream<String> lines = Files.lines(file, StandardCharsets.UTF_8)) {
                System.out.println("lines() 行数 = " + lines.count());
            }

            // 追加内容：显式传 OpenOption
            Files.writeString(file, "\n第四行：追加", StandardCharsets.UTF_8, StandardOpenOption.APPEND);
            try (Stream<String> lines = Files.lines(file, StandardCharsets.UTF_8)) {
                System.out.println("追加后行数 = " + lines.count());
            }
        } catch (IOException ex) {
            System.out.println("读写失败：" + ex.getMessage());
        }

        System.out.println("对比传统 IO：用 FileWriter 要 try-finally 关流，Files 一行搞定，且不会忘关");
        System.out.println("注意：readString 会把整个文件读进内存，几百 MB 的日志文件要用 lines() 或缓冲流");
    }

    /** Files.walk 返回 Stream<Path>，可配合 filter / sorted 做各种遍历；务必 try-with-resources 关闭。 */
    private static void walkDirectory() {
        System.out.println("\n---- 3. Files.walk 遍历目录 ----");

        Path root = BASE_DIR.resolve("nio-tree");
        try {
            // 先造一棵小目录树
            Files.createDirectories(root.resolve("seed"));
            Files.createDirectories(root.resolve("logs/2026"));
            Files.writeString(root.resolve("README.txt"), "根目录说明", StandardCharsets.UTF_8);
            Files.writeString(root.resolve("seed/a.java"), "class A {}", StandardCharsets.UTF_8);
            Files.writeString(root.resolve("seed/b.java"), "class B {}", StandardCharsets.UTF_8);
            Files.writeString(root.resolve("logs/2026/app.log"), "log line", StandardCharsets.UTF_8);
        } catch (IOException ex) {
            System.out.println("准备目录失败：" + ex.getMessage());
            return;
        }

        System.out.println("root = " + root);
        // walk 会包含 root 自身，以及所有层级
        try (Stream<Path> paths = Files.walk(root)) {
            List<Path> all = new ArrayList<>(paths.toList());
            System.out.println("walk 到的条目数（含目录与 root 自身）= " + all.size());
            for (Path path : all) {
                System.out.println("  " + root.relativize(path)
                        + (Files.isDirectory(path) ? "  [目录]" : "  [文件]"));
            }
        } catch (IOException ex) {
            System.out.println("遍历失败：" + ex.getMessage());
        }

        // 常用组合：只找 .java 文件
        try (Stream<Path> paths = Files.walk(root)) {
            List<Path> javaFiles = paths.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".java"))
                    .sorted()
                    .toList();
            System.out.println("只筛 .java 文件 = " + javaFiles.size() + " 个 -> " + javaFiles);
        } catch (IOException ex) {
            System.out.println("遍历失败：" + ex.getMessage());
        }

        // 只看一层：Files.list 或 DirectoryStream（不用 Stream API 时更省）
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(root)) {
            List<String> names = new ArrayList<>();
            for (Path path : stream) {
                names.add(path.getFileName().toString());
            }
            System.out.println("只看第一层=newDirectoryStream -> " + names + "（顺序不保证）");
        } catch (IOException ex) {
            System.out.println("列目录失败：" + ex.getMessage());
        }

        // 删除非空目录的正确姿势：先删文件，再倒序删目录（File.delete 做不到）
        Path toDelete = BASE_DIR.resolve("nio-tree-to-delete");
        try {
            Files.createDirectories(toDelete.resolve("inner"));
            Files.writeString(toDelete.resolve("inner/tmp.txt"), "x", StandardCharsets.UTF_8);
            try (Stream<Path> paths = Files.walk(toDelete)) {
                List<Path> collected = paths.sorted((a, b) -> b.getNameCount() - a.getNameCount()).toList();
                for (Path path : collected) {
                    Files.deleteIfExists(path);
                }
            }
            System.out.println("递归删除非空目录后，exists() = " + Files.exists(toDelete));
        } catch (IOException ex) {
            System.out.println("删除失败：" + ex.getMessage());
        }
    }

    /** 复制与移动：带 Options 才能覆盖已有文件，否则目标存在直接抛 FileAlreadyExistsException。 */
    private static void copyMoveDelete() {
        System.out.println("\n---- 4. Files.copy / move / delete ----");

        Path origin = BASE_DIR.resolve("nio-copy-source.txt");
        Path copy = BASE_DIR.resolve("nio-copy-target.txt");
        Path moved = BASE_DIR.resolve("nio-moved.txt");

        try {
            Files.writeString(origin, "复制源内容", StandardCharsets.UTF_8);
            Files.copy(origin, copy, StandardCopyOption.REPLACE_EXISTING);
            System.out.println("复制成功，大小一致 ? " + (Files.size(origin) == Files.size(copy)));
            System.out.println("源文件仍然存在：" + Files.exists(origin));

            // move：同一分区内是重命名，跨分区则是「复制 + 删除」
            Files.move(copy, moved, StandardCopyOption.REPLACE_EXISTING);
            System.out.println("move 后原路径存在？ " + Files.exists(copy) + "，新路径存在？ " + Files.exists(moved));

            // deleteIfExists 比 delete 更安全：文件不存在也不会抛异常
            boolean deleted = Files.deleteIfExists(moved);
            System.out.println("deleteIfExists 返回 " + deleted + "，再删一次返回 " + Files.deleteIfExists(moved));
        } catch (IOException ex) {
            System.out.println("复制/移动失败：" + ex.getMessage());
        }

        System.out.println("常用 StandardCopyOption：REPLACE_EXISTING 覆盖、COPY_ATTRIBUTES 带上修改时间、ATOMIC_MOVE 原子移动");
    }

    /**
     * Channel + ByteBuffer 是 NIO 的核心：
     * channel.read(buffer) 把数据读进缓冲区（position 前进），
     * buffer.flip() 把 limit 设为 position、position 归零（切换到「读模式」），
     * channel.write(buffer) 把缓冲区内容写出去，
     * buffer.clear() 重置 position 与 limit（切换到「写模式」）。
     */
    private static void channelAndBuffer() {
        System.out.println("\n---- 5. Channel + ByteBuffer 复制文件 ----");

        Path source = BASE_DIR.resolve("nio-channel-source.txt");
        Path target = BASE_DIR.resolve("nio-channel-target.txt");
        StringBuilder text = new StringBuilder();
        for (int i = 1; i <= 200; i++) {
            text.append("第 ").append(i).append(" 行：NIO channel demo\n");
        }

        try {
            Files.writeString(source, text.toString(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            System.out.println("准备源文件失败：" + ex.getMessage());
            return;
        }

        ByteBuffer buffer = ByteBuffer.allocate(512);
        System.out.println("初始化后：capacity = " + buffer.capacity()
                + "，position = " + buffer.position() + "，limit = " + buffer.limit());

        long total = 0;
        int loops = 0;
        try (FileChannel in = FileChannel.open(source, StandardOpenOption.READ);
             FileChannel out = FileChannel.open(target, StandardOpenOption.CREATE,
                     StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {

            while (in.read(buffer) != -1) {
                loops++;
                System.out.println("  第 " + loops + " 轮：read 之后 position = " + buffer.position()
                        + "，limit = " + buffer.limit());
                // 切换为读模式：limit = position，position = 0
                buffer.flip();
                System.out.println("           flip 之后 position = " + buffer.position()
                        + "，limit = " + buffer.limit() + "，remaining = " + buffer.remaining());
                while (buffer.hasRemaining()) {
                    total += out.write(buffer);
                }
                // 清空缓冲区，准备下一轮写入（不会真的清零数据，只是重置指针）
                buffer.clear();
            }
        } catch (IOException ex) {
            System.out.println("Channel 复制失败：" + ex.getMessage());
            return;
        }

        System.out.println("共循环 " + loops + " 轮，写入 " + total + " 字节（缓冲区 512 字节）");
        try {
            System.out.println("源文件 " + Files.size(source) + " 字节，目标文件 " + Files.size(target) + " 字节，一致 ? "
                    + (Files.size(source) == Files.size(target)));
        } catch (IOException ex) {
            System.out.println("读取大小失败：" + ex.getMessage());
        }

        // JDK 常用简写：transferTo 直接在内核层搬运，零拷贝（不经过用户缓冲区）
        Path fastCopy = BASE_DIR.resolve("nio-channel-fast.txt");
        try (FileChannel in = FileChannel.open(source, StandardOpenOption.READ);
             FileChannel out = FileChannel.open(fastCopy, StandardOpenOption.CREATE,
                     StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            long transferred = in.transferTo(0, in.size(), out);
            System.out.println("transferTo 零拷贝搬运 = " + transferred + " 字节（大文件复制首选）");
        } catch (IOException ex) {
            System.out.println("零拷贝失败：" + ex.getMessage());
        }

        System.out.println("记住三个动作：写完要 flip 才能读，读完要 clear 才能继续写，compact 用于「读完一部分还想保留剩余」");
    }

    /** NIO 与传统 IO 的分工：文件读写用 Files 足够，真正体现 NIO 价值的是网络非阻塞。 */
    private static void compareWithIo() {
        System.out.println("\n---- 6. NIO 与传统 IO 的取舍 ----");

        System.out.println("+--------------+-------------------------+-------------------------------+");
        System.out.println("| 维度         | 传统 IO（java.io）      | NIO（java.nio）               |");
        System.out.println("+--------------+-------------------------+-------------------------------+");
        System.out.println("| 数据单位     | 字节流/字符流           | Buffer（块）                  |");
        System.out.println("| 阻塞模型     | 阻塞                    | 支持非阻塞 + Selector 多路复用|");
        System.out.println("| 方向         | 单向（读或写各一个流）  | 双向（一个 Channel 可读可写） |");
        System.out.println("| 复制方式     | 用户缓冲区多次拷贝      | transferTo 可零拷贝           |");
        System.out.println("| 典型使用者   | 早期代码、简单文件读写  | Netty、Tomcat NIO、Kafka      |");
        System.out.println("+--------------+-------------------------+-------------------------------+");

        System.out.println("实践建议：");
        System.out.println("  1) 读写文件：直接用 Files + Path，不要自己攒流（本文件上半部分已示范）");
        System.out.println("  2) 处理大文件：Files.lines() 或 FileChannel + ByteBuffer，避免一次读进内存");
        System.out.println("  3) 写网络服务：用 Netty 这类框架，不要手写 Selector");
        System.out.println("本节目录（未删除）：" + BASE_DIR);
    }
}
