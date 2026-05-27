package org.example.ss11_bt3.repository;

import org.example.ss11_bt3.model.ShoppingCart;
import java.util.Optional;

public interface CartRepository {
    Optional<ShoppingCart> findByUserId(Long userId);
    ShoppingCart save(ShoppingCart cart);
}
