package org.example.ss11_bt3.service;

import org.example.ss11_bt3.model.CartItem;
import org.example.ss11_bt3.model.Product;
import org.example.ss11_bt3.model.ShoppingCart;
import org.example.ss11_bt3.repository.CartRepository;
import org.example.ss11_bt3.repository.ProductRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShoppingCartServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CartRepository cartRepository;

    @InjectMocks
    private ShoppingCartService shoppingCartService;

    // --- Happy Path Tests ---

    @Test
    @DisplayName("Thêm sản phẩm mới vào giỏ hàng thành công")
    void testAddProductToCart_Success_NewItem() {
        Long userId = 1L;
        Long productId = 10L;
        int quantity = 2;
        Product product = new Product(productId, "Laptop", 1000.0, 5);

        when(productRepository.findById(productId)).thenReturn(product);
        when(cartRepository.findByUserId(userId)).thenReturn(Optional.empty());
        when(cartRepository.save(any(ShoppingCart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ShoppingCart result = shoppingCartService.addProductToCart(userId, productId, quantity);

        assertNotNull(result);
        assertEquals(1, result.getItems().size());
        assertEquals(quantity, result.getItems().get(0).getQuantity());
        verify(cartRepository).save(any(ShoppingCart.class));
    }

    @Test
    @DisplayName("Tăng số lượng khi thêm sản phẩm đã có trong giỏ hàng")
    void testAddProductToCart_Success_ExistingItem() {
        Long userId = 1L;
        Long productId = 10L;
        Product product = new Product(productId, "Laptop", 1000.0, 10);
        ShoppingCart cart = new ShoppingCart(userId);
        cart.addItem(new CartItem(productId, 3));

        when(productRepository.findById(productId)).thenReturn(product);
        when(cartRepository.findByUserId(userId)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(ShoppingCart.class))).thenReturn(cart);

        shoppingCartService.addProductToCart(userId, productId, 2);

        assertEquals(5, cart.findItemByProductId(productId).get().getQuantity());
        verify(cartRepository).save(cart);
    }

    @Test
    @DisplayName("Cập nhật số lượng sản phẩm trong giỏ hàng thành công")
    void testUpdateProductQuantity_Success() {
        Long userId = 1L;
        Long productId = 10L;
        Product product = new Product(productId, "Laptop", 1000.0, 10);
        ShoppingCart cart = new ShoppingCart(userId);
        cart.addItem(new CartItem(productId, 3));

        when(cartRepository.findByUserId(userId)).thenReturn(Optional.of(cart));
        when(productRepository.findById(productId)).thenReturn(product);
        when(cartRepository.save(any(ShoppingCart.class))).thenReturn(cart);

        shoppingCartService.updateProductQuantity(userId, productId, 7);

        assertEquals(7, cart.findItemByProductId(productId).get().getQuantity());
        verify(cartRepository).save(cart);
    }

    @Test
    @DisplayName("Xóa sản phẩm khỏi giỏ hàng thành công")
    void testRemoveProductFromCart_Success() {
        Long userId = 1L;
        Long productId = 10L;
        ShoppingCart cart = new ShoppingCart(userId);
        cart.addItem(new CartItem(productId, 3));

        when(cartRepository.findByUserId(userId)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(ShoppingCart.class))).thenReturn(cart);

        shoppingCartService.removeProductFromCart(userId, productId);

        assertTrue(cart.getItems().isEmpty());
        verify(cartRepository).save(cart);
    }

    // --- Unhappy Path Tests ---

    @Test
    @DisplayName("Thêm sản phẩm thất bại do không đủ tồn kho")
    void testAddProductToCart_Fail_NotEnoughStock() {
        Long userId = 1L;
        Long productId = 10L;
        Product product = new Product(productId, "Laptop", 1000.0, 3);

        when(productRepository.findById(productId)).thenReturn(product);
        when(cartRepository.findByUserId(userId)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> 
            shoppingCartService.addProductToCart(userId, productId, 5)
        );
        verify(cartRepository, never()).save(any());
    }

    @Test
    @DisplayName("Cập nhật số lượng thất bại do số lượng không dương")
    void testUpdateProductQuantity_Fail_InvalidQuantity() {
        assertThrows(IllegalArgumentException.class, () -> 
            shoppingCartService.updateProductQuantity(1L, 10L, 0)
        );
    }

    // --- Special Scenarios (Part 1 & 2 requirements) ---

    @Test
    @DisplayName("Cập nhật vượt quá tồn kho mới (do người khác đã mua bớt)")
    void testUpdateQuantity_Fail_StockReducedByOtherUser() {
        Long userId = 1L;
        Long productId = 10L;
        // Ban đầu User A có 5 Laptop trong giỏ. Tồn kho thực tế lúc này chỉ còn 3.
        Product product = new Product(productId, "Laptop", 1000.0, 3); 
        ShoppingCart cart = new ShoppingCart(userId);
        cart.addItem(new CartItem(productId, 5));

        when(cartRepository.findByUserId(userId)).thenReturn(Optional.of(cart));
        when(productRepository.findById(productId)).thenReturn(product);

        // User A cố gắng cập nhật lên 7, nhưng tồn kho chỉ còn 3
        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> 
            shoppingCartService.updateProductQuantity(userId, productId, 7)
        );
        
        assertTrue(exception.getMessage().contains("Not enough stock"));
        verify(cartRepository, never()).save(any());
    }

    @Test
    @DisplayName("Tự động tạo giỏ hàng mới khi thêm sản phẩm cho người dùng chưa có giỏ")
    void testAddProductToCart_CreateNewCart() {
        Long userId = 99L;
        Long productId = 10L;
        Product product = new Product(productId, "Laptop", 1000.0, 10);

        when(productRepository.findById(productId)).thenReturn(product);
        when(cartRepository.findByUserId(userId)).thenReturn(Optional.empty());
        
        ArgumentCaptor<ShoppingCart> cartCaptor = ArgumentCaptor.forClass(ShoppingCart.class);
        when(cartRepository.save(cartCaptor.capture())).thenAnswer(inv -> inv.getArgument(0));

        shoppingCartService.addProductToCart(userId, productId, 1);

        ShoppingCart savedCart = cartCaptor.getValue();
        assertEquals(userId, savedCart.getUserId());
        assertEquals(1, savedCart.getItems().size());
    }

    @Test
    @DisplayName("Xóa sản phẩm khỏi giỏ hàng khi sản phẩm không còn tồn tại trong hệ thống")
    void testRemoveProductFromCart_ProductDeletedInSystem() {
        Long userId = 1L;
        Long productId = 10L;
        ShoppingCart cart = new ShoppingCart(userId);
        cart.addItem(new CartItem(productId, 2));

        when(cartRepository.findByUserId(userId)).thenReturn(Optional.of(cart));
        // Lưu ý: removeProductFromCart không gọi productRepository.findById theo logic hiện tại
        // nên việc sản phẩm bị xóa khỏi DB không ảnh hưởng đến việc xóa khỏi giỏ.
        when(cartRepository.save(any(ShoppingCart.class))).thenReturn(cart);

        shoppingCartService.removeProductFromCart(userId, productId);

        assertTrue(cart.findItemByProductId(productId).isEmpty());
        verify(cartRepository).save(cart);
    }

    @Test
    @DisplayName("Cập nhật số lượng sản phẩm khi sản phẩm đã bị xóa khỏi hệ thống")
    void testUpdateProductQuantity_ProductDeletedInSystem_ThrowsException() {
        Long userId = 1L;
        Long productId = 10L;
        ShoppingCart cart = new ShoppingCart(userId);
        cart.addItem(new CartItem(productId, 2));

        when(cartRepository.findByUserId(userId)).thenReturn(Optional.of(cart));
        when(productRepository.findById(productId)).thenReturn(null); // Sản phẩm bị xóa

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> 
            shoppingCartService.updateProductQuantity(userId, productId, 5)
        );

        assertTrue(exception.getMessage().contains("Product not found in database"));
        verify(cartRepository, never()).save(any());
    }
}
