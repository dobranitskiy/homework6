package com.homework.model;

import com.homework.csv.CsvName;

public class Employee {

    private int id;

    @CsvName("full_name")
    private String name;

    private Address address;

    public Employee() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public Address getAddress() { return address; }
    public void setAddress(Address address) { this.address = address; }

    @Override
    public String toString() {
        return "Employee{id=" + id + ", name='" + name + "', address=" + address + "}";
    }
}
