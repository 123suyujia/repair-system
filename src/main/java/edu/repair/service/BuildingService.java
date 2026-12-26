package edu.repair.service;

import java.util.List;

/** 楼栋 / 区域列表（宿管数据范围 + 新建报修的楼栋下拉）——唯一维护处。 */
public final class BuildingService {
    private BuildingService() {}

    private static final List<String> BUILDINGS = List.of(
            "图书馆", "教学楼A", "3号宿舍楼", "体育馆", "科技楼",
            "一教楼", "5号宿舍楼", "实验楼", "东门", "二食堂", "其他");

    public static List<String> list() {
        return BUILDINGS;
    }

    public static boolean isValid(String building) {
        return building != null && BUILDINGS.contains(building);
    }
}
