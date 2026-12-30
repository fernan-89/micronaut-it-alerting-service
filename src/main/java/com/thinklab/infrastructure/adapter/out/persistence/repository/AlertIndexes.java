package com.thinklab.infrastructure.adapter.out.persistence.repository;

import com.mongodb.client.model.IndexModel;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.thinklab.kit.data.DeclaredIndexes;
import jakarta.inject.Singleton;
import org.bson.Document;

import java.util.List;

/**
 * The indexes of the collection, which the kit creates at startup (kit ADR-012). One check has at most one open alert, and there is one
 * index for each way the alerts are looked for.
 */
@Singleton
public class AlertIndexes implements DeclaredIndexes {

    @Override
    public String collection() {
        return AlertMongoRepositoryAdapter.COLLECTION_NAME;
    }

    @Override
    public List<IndexModel> indexes() {
        return List.of(
                new IndexModel(Indexes.ascending("organisationId", "checkId"),
                        new IndexOptions().name("organisationId_1_checkId_1_open")
                                .unique(true).partialFilterExpression(new Document("status", "OPEN"))),
                new IndexModel(Indexes.compoundIndex(Indexes.ascending("organisationId", "status"), Indexes.descending("openedAt")),
                        new IndexOptions().name("organisationId_1_status_1_openedAt_-1")),
                new IndexModel(Indexes.ascending("status"), new IndexOptions().name("status_1")),
                new IndexModel(Indexes.compoundIndex(Indexes.ascending("organisationId", "status"), Indexes.descending("resolvedAt")),
                        new IndexOptions().name("organisationId_1_status_1_resolvedAt_-1")),
                AlertMongoRepositoryAdapter.NEWEST_FIRST.index("organisationId"));
    }
}
