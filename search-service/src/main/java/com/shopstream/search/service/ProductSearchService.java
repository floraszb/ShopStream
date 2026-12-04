package com.shopstream.search.service;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;
import com.shopstream.search.model.SearchProduct;

import java.util.ArrayList;
import java.util.List;

@Service
public class ProductSearchService {

    private final ElasticsearchOperations operations;

    public ProductSearchService(ElasticsearchOperations operations) {
        this.operations = operations;
    }

    public Page<SearchProduct> search(String text, String category,
                                      Double minPrice, Double maxPrice, Pageable pageable) {
        if (minPrice != null && minPrice < 0) {
            throw new IllegalArgumentException("minPrice cannot be negative.");
        }
        if (maxPrice != null && maxPrice < 0) {
            throw new IllegalArgumentException("maxPrice cannot be negative.");
        }
        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            throw new IllegalArgumentException("minPrice must be less than or equal to maxPrice.");
        }

        List<Query> must = new ArrayList<>();
        List<Query> filters = new ArrayList<>();

        if (text != null && !text.isBlank()) {
            must.add(Query.of(q -> q.multiMatch(m -> m
                    .query(text.trim())
                    .fields("name", "description"))));
        }

        if (category != null && !category.isBlank()) {
            filters.add(Query.of(q -> q.term(t -> t
                    .field("category")
                    .value(FieldValue.of(category.trim())))));
        }

        if (minPrice != null || maxPrice != null) {
            filters.add(Query.of(q -> q.range(r -> r.number(n -> {
                n.field("price");
                if (minPrice != null) n.gte(minPrice);
                if (maxPrice != null) n.lte(maxPrice);
                return n;
            }))));
        }

        Query combinedQuery;
        if (must.isEmpty() && filters.isEmpty()) {
            combinedQuery = Query.of(q -> q.matchAll(m -> m));
        } else {
            combinedQuery = Query.of(q -> q.bool(b -> b.must(must).filter(filters)));
        }

        NativeQuery query = NativeQuery.builder()
                .withQuery(combinedQuery)
                .withPageable(pageable)
                .build();

        SearchHits<SearchProduct> hits = operations.search(query, SearchProduct.class);
        List<SearchProduct> content = hits.getSearchHits().stream()
                .map(SearchHit::getContent)
                .toList();
        return new PageImpl<>(content, pageable, hits.getTotalHits());
    }
}
