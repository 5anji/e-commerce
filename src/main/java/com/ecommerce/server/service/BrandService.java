package com.ecommerce.server.service;

import com.ecommerce.server.dto.brand.BrandRequest;
import com.ecommerce.server.dto.brand.BrandResponse;
import com.ecommerce.server.dto.brand.BrandUpdateRequest;
import com.ecommerce.server.entity.Brand;
import com.ecommerce.server.repository.BrandRepository;
import com.ecommerce.server.repository.ProductRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class BrandService {
    private final BrandRepository brandRepository;
    private final ProductRepository productRepository;

    public BrandService(
            BrandRepository brandRepository,
            ProductRepository productRepository
    ) {
        this.brandRepository = brandRepository;
        this.productRepository = productRepository;
    }

    public List<BrandResponse> findAll() {
        return brandRepository
                .findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public BrandResponse findById(Long id) {
        return brandRepository
                .findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Brand not found"
                ));
    }

    @Transactional
    public BrandResponse create(BrandRequest request) {
        String name = request.name().trim();
        String country = request.country().trim();

        if (brandRepository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A brand with this name already exists"
            );
        }

        Brand brand = new Brand(
                name,
                country,
                request.rating(),
                request.description()
        );

        return toResponse(brandRepository.save(brand));
    }

    @Transactional
    public BrandResponse update(Long id, BrandUpdateRequest request) {
        Brand brand = brandRepository
                .findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Brand not found"
                ));

        if (request.name() != null) {
            String name = request.name().trim();

            if (name.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Name must not be blank"
                );
            }

            if (brandRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "A brand with this name already exists"
                );
            }

            brand.setName(name);
        }

        if (request.country() != null) {
            String country = request.country().trim();

            if (country.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Country must not be blank"
                );
            }

            brand.setCountry(country);
        }

        if (request.rating() != null) {
            brand.setRating(request.rating());
        }

        if (request.description() != null) {
            brand.setDescription(request.description());
        }

        return toResponse(brandRepository.save(brand));
    }

    @Transactional
    public void delete(Long id) {
        if (!brandRepository.existsById(id)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Brand not found"
            );
        }

        if (productRepository.existsByBrandId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Brand is still linked to products"
            );
        }

        brandRepository.deleteById(id);
    }

    private BrandResponse toResponse(Brand brand) {
        return new BrandResponse(
                brand.getId(),
                brand.getName(),
                brand.getCountry(),
                brand.getRating(),
                brand.getDescription()
        );
    }
}
