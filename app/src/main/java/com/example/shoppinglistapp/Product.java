package com.example.shoppinglistapp;

public class Product {
    public String name;
    public String barcode;
    public boolean isChecked;

    public Product() {
    }

    public Product(String name, String barcode) {
        this.name = name;
        this.barcode = barcode;
        this.isChecked = false;
    }
}