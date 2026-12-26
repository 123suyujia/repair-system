package edu.repair.model;

/** 系统中的四种角色（DORM_MANAGER = 宿管，只读、只看本楼栋）。 */
public enum Role {
    STUDENT("学生/报修人"),
    TECHNICIAN("维修工"),
    ADMIN("管理员"),
    DORM_MANAGER("宿管");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
