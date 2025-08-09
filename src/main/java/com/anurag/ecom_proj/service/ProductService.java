package com.anurag.ecom_proj.service;

import com.anurag.ecom_proj.model.Product;
import com.anurag.ecom_proj.repo.ProductRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Service
public class ProductService {


    @Autowired
    private ProductRepo repo;

    public List<Product> getAllproducts()
    {
     // this is where it will give the values from database so wee need a repo
      return repo.findAll();

    }

    public Product getProductById(int id) {

        return repo.findById(id).orElse(new Product()); // show return error status code
    }

    public Product addProduct(Product product, MultipartFile imageFile) throws IOException {
        // get image name , type and convert into bytes

        product.setImageName(imageFile.getOriginalFilename());
        product.setImageType(imageFile.getContentType());
        product.setImageData(imageFile.getBytes());

       return repo.save(product);
    }
    // update
    public Product updateProduct(int id, Product product, MultipartFile imageFile) throws IOException {
        product.setImageData(imageFile.getBytes());
        product.setImageName(imageFile.getOriginalFilename());
        product.setImageType(imageFile.getContentType());
        return repo.save(product);
    }

    public void deleteProduct(int id) {
        repo.deleteById(id);
    }

    public List<Product> searchProducts(String keyword) {
        return repo.searchProducts(keyword);
    }
}
