package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Customer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Manages customer registration, lookup, and wallet top-ups.
 */
public class CustomerService {
    private final Map<String, Customer> customers = new LinkedHashMap<>();

    public Customer registerCustomer(String name, String phone, Location initialLocation, String upiId) {
        return registerCustomer(name, phone, initialLocation, upiId, Money.ZERO);
    }

    public Customer registerCustomer(String name, String phone, Location initialLocation,
                                     String upiId, Money initialWallet) {
        Customer customer = new Customer(name, phone, initialLocation, upiId, initialWallet);
        customers.put(customer.getId(), customer);
        return customer;
    }

    public Customer findById(String customerId) {
        Objects.requireNonNull(customerId, "Customer ID cannot be null");
        Customer customer = customers.get(customerId);
        if (customer == null) {
            throw new IllegalArgumentException("Customer not found: " + customerId);
        }
        return customer;
    }

    public void topUpWallet(String customerId, Money amount) {
        findById(customerId).topUpWallet(amount);
    }

    public List<Customer> getAllCustomers() {
        return Collections.unmodifiableList(new ArrayList<>(customers.values()));
    }
}
