package com.shopstream.search.repository;

import com.shopstream.search.model.SearchProduct;
import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

public interface SearchProductRepository extends ElasticsearchRepository<SearchProduct, String> {
}
