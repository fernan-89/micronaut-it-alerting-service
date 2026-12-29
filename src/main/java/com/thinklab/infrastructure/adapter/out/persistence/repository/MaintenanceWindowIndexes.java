package com.thinklab.infrastructure.adapter.out.persistence.repository;

import com.mongodb.client.model.IndexModel;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.thinklab.kit.data.DeclaredIndexes;
import jakarta.inject.Singleton;

import java.util.List;

/** The indexes of the collection, which the kit creates at startup (kit ADR-012). The windows that are open now. */
@Singleton
public class MaintenanceWindowIndexes implements DeclaredIndexes {

    @Override
    public String collection() {
        return MaintenanceWindowMongoRepositoryAdapter.COLLECTION_NAME;
    }

    @Override
    public List<IndexModel> indexes() {
        return List.of(
                new IndexModel(Indexes.ascending("organisationId", "status", "endsAt"), new IndexOptions().name("organisationId_1_status_1_endsAt_1")));
    }
}
