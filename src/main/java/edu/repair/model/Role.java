package edu.repair.model;

/** 系统中的三种角色。 */
public enum Role {
    STUDENT("学生/报修人"),
    TECHNICIAN("维修工"),
    ADMIN("管理员");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
