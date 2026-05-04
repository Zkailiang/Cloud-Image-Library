package com.zkl.cloudimagelibrarybackend.api.imagesearch;

import com.zkl.cloudimagelibrarybackend.api.imagesearch.model.ImageSearchResult;
import com.zkl.cloudimagelibrarybackend.api.imagesearch.sub.GetImageFirstUrlApi;
import com.zkl.cloudimagelibrarybackend.api.imagesearch.sub.GetImageListApi;
import com.zkl.cloudimagelibrarybackend.api.imagesearch.sub.GetImagePageUrlApi;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

@Slf4j
public class ImageSearchApiFacade {
    public static List<ImageSearchResult> searchImage(String imageUrl){
        String imagePageUrl = GetImagePageUrlApi.getImagePageUrl(imageUrl);
        String imageFirstUrl = GetImageFirstUrlApi.getImageFirstUrl(imagePageUrl);
        List<ImageSearchResult> imageList = GetImageListApi.getImageList(imageFirstUrl);
        return imageList;
    }
    public static void main(String[] args) {
        List<ImageSearchResult> imageList = searchImage("https://gips3.baidu.com/it/u=3439274158,1775482772&fm=3074&app=3074&f=PNG?w=2048&h=2048");
        System.out.println("结果列表" + imageList);

    }
}
