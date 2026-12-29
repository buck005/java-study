package com.javastudy.stage01.basics;

import java.util.Arrays;

/**
 * 【本节目标】
 * 1. 掌握一维/二维数组的声明、创建、length、遍历方式，理解「长度固定、类型固定」的约束。
 * 2. 会用 Arrays 工具类（toString / sort / copyOf / fill / equals / binarySearch）。
 * 3. 理解数组是对象：赋值和方法传参传的都是引用副本，所以「改内容可见、换引用不可见」。
 *
 * 【阅读顺序】
 * demoOneDimension -> demoTwoDimension -> demoArraysUtil -> demoOutOfBounds -> demoArrayIsObject。
 *
 * 【观察点】
 * - new int[5] 里默认全是 0（不是 undefined）。
 * - Arrays.copyOf 既能扩容也能截断，返回的是新数组。
 * - 越界访问打印出的异常类型与下标。
 * - modifyContent 修改了原数组，而 reassign 之后外部数组没有任何变化。
 */
public class ArrayDemo {

    public static void run() {
        demoOneDimension();
        demoTwoDimension();
        demoArraysUtil();
        demoOutOfBounds();
        demoArrayIsObject();
    }

    private static void demoOneDimension() {
        // 两种写法等价，Java 习惯把 [] 放在类型后面（int[] a），表示「a 是 int 数组」
        int[] emptySlots = new int[5];
        int[] scores = {90, 85, 60, 100};

        // 数组是对象，length 是字段（不是方法！JS 是 arr.length 属性，ObjC 才是 length()）
        System.out.println("new int[5] 的默认内容：" + Arrays.toString(emptySlots) + "，length = " + emptySlots.length);
        System.out.println("静态初始化：" + Arrays.toString(scores) + "，length = " + scores.length);

        // 普通 for：能拿到下标，可以边遍历边改
        for (int i = 0; i < scores.length; i++) {
            scores[i] = scores[i] + 5; // 每人加 5 分
        }
        System.out.println("遍历时修改后：" + Arrays.toString(scores));

        // 增强 for：代码更短，但拿到的是元素的副本，改它不影响数组
        int total = 0;
        for (int score : scores) {
            total += score;
        }
        System.out.println("总分 = " + total + "，平均分 = " + (total / scores.length) + "（整数除法会截断小数）");
        System.out.println("平均分（保留小数）= " + ((double) total / scores.length));

        // 与 JS 数组的关键差别：长度固定、元素类型固定、没有 push/pop/splice
        // scores[4] = 1;  // 运行时抛 ArrayIndexOutOfBoundsException，不能像 JS 那样自动扩容
        System.out.println("需要动态长度就换 ArrayList（阶段 3 讲），数组只适合「长度已知」的场景。");
    }

    private static void demoTwoDimension() {
        // 二维数组本质是「数组的数组」：先分配 3 行，再给每行分配 4 列
        int[][] matrix = new int[3][4];
        for (int i = 0; i < matrix.length; i++) {
            for (int j = 0; j < matrix[i].length; j++) {
                matrix[i][j] = (i + 1) * (j + 1);
            }
        }
        // 二维数组不能用 Arrays.toString（那样只会打印每行的地址），要用 deepToString
        System.out.println("3x4 乘法表：" + Arrays.deepToString(matrix));

        // 静态初始化 + 「锯齿数组」：每行长度可以不同（Java 不要求是矩形）
        int[][] ragged = {
                {1},
                {2, 3},
                {4, 5, 6}
        };
        System.out.println("锯齿数组长度：" + ragged.length + " 行，每行长度分别是 "
                + ragged[0].length + "、" + ragged[1].length + "、" + ragged[2].length);
        for (int i = 0; i < ragged.length; i++) {
            // 注意内层要用 ragged[i].length，不能写 ragged[0].length
            System.out.println("  第 " + i + " 行：" + Arrays.toString(ragged[i]));
        }

        System.out.println("踩坑提醒：int[][] a = new int[3][]; 是合法的，但 a[0][0] 会 NPE，因为行还没创建。");
    }

    private static void demoArraysUtil() {
        int[] data = {5, 2, 9, 1, 7};

        // Arrays 是 java.util 下的工具类，全是 static 方法，和 JS 的 Array.prototype 方法不是一个思路
        System.out.println("原始：" + Arrays.toString(data));

        int[] sorted = Arrays.copyOf(data, data.length); // 先复制再排序，避免改到原数组
        Arrays.sort(sorted);
        System.out.println("排序后副本：" + Arrays.toString(sorted) + "，原数组仍是 " + Arrays.toString(data));

        // copyOf 常用于「扩容」：新长度更大时，多出来的位置是默认值
        int[] expanded = Arrays.copyOf(data, 8);
        System.out.println("copyOf 扩容到 8：" + Arrays.toString(expanded));

        // 长度更小时就是截断
        int[] truncated = Arrays.copyOf(data, 3);
        System.out.println("copyOf 截断到 3：" + Arrays.toString(truncated));

        // 区间复制：[from, to) 左闭右开，和 JS slice 一致
        int[] range = Arrays.copyOfRange(data, 1, 4);
        System.out.println("copyOfRange(1, 4)：" + Arrays.toString(range));

        // fill 批量填充，常用于初始化默认值
        int[] filled = new int[5];
        Arrays.fill(filled, 7);
        System.out.println("Arrays.fill(7)：" + Arrays.toString(filled));

        // equals 比较的是「内容是否逐个相等」；直接用 == 比的是地址
        int[] x = {1, 2, 3};
        int[] y = {1, 2, 3};
        System.out.println("x == y -> " + (x == y) + "，Arrays.equals(x, y) -> " + Arrays.equals(x, y));

        // binarySearch 要求数组「已经排序」，否则结果是未定义的；找到返回下标，找不到返回负数
        System.out.println("在排序后的数组里查 7：下标 " + Arrays.binarySearch(sorted, 7));
        System.out.println("查不存在的 100：返回 " + Arrays.binarySearch(sorted, 100) + "（负数表示插入点）");

        // Arrays.asList 返回的列表长度固定，add / remove 会抛 UnsupportedOperationException（阶段 3 细讲）
        System.out.println("Arrays.asList 快速构造列表：" + Arrays.asList("a", "b", "c"));
    }

    private static void demoOutOfBounds() {
        int[] data = {10, 20, 30};
        // 合法下标是 0 ~ length-1，越界是运行时异常（编译期不检查，因为下标可能是变量算出来的）
        try {
            System.out.println(data[3]);
        } catch (ArrayIndexOutOfBoundsException e) {
            // 异常信息里带上了非法下标，这是排查问题的关键线索
            System.out.println("访问 data[3] 抛异常：" + e.getMessage());
        }
        try {
            int index = -1;
            System.out.println(data[index]);
        } catch (ArrayIndexOutOfBoundsException e) {
            System.out.println("负下标同样抛异常：" + e.getMessage());
        }
        System.out.println("正确做法：访问前先判断 0 <= index && index < data.length");

        // 与 JS 对比：JS 里 arr[3] 只是 undefined，不会报错，所以这类 bug 到线上才炸；Java 立刻抛异常反而好排查
        String[] names = new String[2];
        System.out.println("引用类型数组元素默认是 null：" + names[0] + "（不是空字符串，直接用会 NPE）");
    }

    private static void demoArrayIsObject() {
        int[] data = {1, 2, 3};

        // 现象一：两个变量指向同一个数组对象（别名），通过任何一个改内容都能被另一个看到
        int[] alias = data;
        alias[0] = 100;
        System.out.println("alias[0] = 100 之后，data = " + Arrays.toString(data) + "（同一个对象）");

        // 现象二：方法内修改元素内容，外部能看到
        modifyContent(data);
        System.out.println("modifyContent 之后 data = " + Arrays.toString(data));

        // 现象三：方法内把形参指向新数组，外部看不到 —— 这就是「Java 只有值传递」的直接证据
        reassign(data);
        System.out.println("reassign 之后 data = " + Arrays.toString(data) + "（外部引用没变）");

        // 想真正复制一份内容，要显式复制（浅拷贝）
        int[] realCopy = Arrays.copyOf(data, data.length);
        realCopy[0] = -999;
        System.out.println("真正复制后改副本：" + Arrays.toString(realCopy) + "，原数组：" + Arrays.toString(data));

        // 数组是对象，所以也能调用 Object 的方法
        System.out.println("数组的类名：" + data.getClass().getName() + "，toString 默认输出：" + data);
    }

    private static void modifyContent(int[] arr) {
        arr[0] = 888;
    }

    private static void reassign(int[] arr) {
        arr = new int[]{9, 9, 9};
        System.out.println("  方法内部 arr 指向了新数组：" + Arrays.toString(arr));
    }
}
