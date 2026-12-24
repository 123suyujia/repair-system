package edu.repair.service;

import edu.repair.dao.CategoryDao;
import edu.repair.model.Category;
import edu.repair.util.Db;

import java.util.List;

/** 报修分类查询。 */
public final class CategoryService {
    private CategoryService() {}

    public static List<Category> list() {
        return Db.inConnection(CategoryDao::findAllActive);
    }
}
