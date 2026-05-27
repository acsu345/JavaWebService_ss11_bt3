package org.example.ss11_bt3.repository;

import org.example.ss11_bt3.model.Product;

public interface ProductRepository {
    Product findById(Long id);
    void save(Product product);
}
