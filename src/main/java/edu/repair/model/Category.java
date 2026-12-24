package edu.repair.model;

/** 报修分类（category 表的一行）。 */
public record Category(int id, String name, int sort, boolean active) {
}
