package com.atguigu.tingshu;

import cn.hutool.extra.pinyin.PinyinUtil;
import com.atguigu.tingshu.common.util.PinYinUtils;
import org.junit.jupiter.api.Test;

public class PinyinTest {

    @Test
    public void test1(){

        String result1 = PinYinUtils.getFirstLetter("周杰伦-张惠妹-陶喆");
        String result2 = PinYinUtils.toHanyuPinyin("周杰伦");
        System.out.println(result2);
    }
}
