package com.oibsip.unitconverter;

public class Currency {
    public final String code;
    public final String name;

    public Currency(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String label() {
        return code + " · " + name;
    }

    @Override
    public String toString() {
        return label();
    }
}
