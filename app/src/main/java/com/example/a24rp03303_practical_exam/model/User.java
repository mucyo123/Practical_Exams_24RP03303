package com.example.a24rp03303_practical_exam.model;

import org.json.JSONObject;
import java.io.Serializable;

public class User implements Serializable {
    public static final String ROLE_STAFF_REQUESTER = "staff_requester";
    public static final String ROLE_PRINT_OPERATOR = "print_operator";

    private final int userId;
    private final String fullName;
    private final String username;
    private final String role;

    public User(int userId, String fullName, String username, String role) {
        this.userId = userId;
        this.fullName = fullName;
        this.username = username;
        this.role = role;
    }

    public static User fromJson(JSONObject obj) {
        return new User(
                obj.optInt("user_id", 0),
                obj.optString("full_name", ""),
                obj.optString("username", ""),
                obj.optString("role", "")
        );
    }

    public int getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getUsername() {
        return username;
    }

    public String getRole() {
        return role;
    }

    public boolean isPrintOperator() {
        return ROLE_PRINT_OPERATOR.equals(role);
    }

    public boolean isStaffRequester() {
        return ROLE_STAFF_REQUESTER.equals(role);
    }

    public String getRoleDisplayName() {
        return isPrintOperator() ? "Print Operator" : "Staff Requester";
    }
}
