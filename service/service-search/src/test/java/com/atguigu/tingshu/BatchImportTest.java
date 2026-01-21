package com.atguigu.tingshu;


import com.atguigu.tingshu.model.album.AlbumInfo;
import com.atguigu.tingshu.search.service.SearchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
public class BatchImportTest {


    @Autowired
    private SearchService searchService;

    @Test
    public void testBatchImport(){

        for (long i = 1578; i <= 1611; i++) {
            try {
                searchService.upperAlbum(i);
                System.out.println("导入成功：" + i);
            } catch (Exception e) {
                System.out.println("导入失败：" + i);
            }
        }
    }
}
