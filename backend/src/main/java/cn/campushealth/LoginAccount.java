package cn.campushealth;

import java.util.Map;

import static cn.campushealth.Database.bool;
import static cn.campushealth.Database.str;

record LoginAccount(Actor actor, String passwordHash, boolean enabled, String registrationStatus) {
    static LoginAccount fromRow(Map<String, Object> row) {
        return new LoginAccount(Actor.from(row), str(row, "password_hash"),
                bool(row.get("enabled")), str(row, "registration_status"));
    }
}
