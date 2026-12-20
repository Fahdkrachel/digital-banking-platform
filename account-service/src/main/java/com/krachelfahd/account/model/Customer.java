package com.krachelfahd.account.model;

import jakarta.persistence.*;

@Entity
@Table(name = "customers")
public class Customer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false) private String name;
    @Column(nullable = false, unique = true) private String email;
    @Column(name = "branch_code", nullable = false) private String branchCode;

    protected Customer() {}
    public Customer(String name, String email, String branchCode) {
        this.name = name;
        this.email = email;
        this.branchCode = branchCode;
    }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getBranchCode() { return branchCode; }
}
