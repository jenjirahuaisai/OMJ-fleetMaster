package com.nhlstenden.fleetmaster.account.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "app_role")
public class AppRole {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "role_id")
    private Integer id;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false)
    private String description;

    protected AppRole() {}

    public Integer getId() { return id; }
    public String getCode() { return code; }
}
