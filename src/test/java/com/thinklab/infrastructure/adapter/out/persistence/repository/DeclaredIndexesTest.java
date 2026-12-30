package com.thinklab.infrastructure.adapter.out.persistence.repository;

import com.mongodb.client.model.IndexModel;
import com.thinklab.kit.data.DeclaredIndexes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Which indexes the service asks the kit for. That MongoDB creates and obeys them is proved in the integration suite. */
class DeclaredIndexesTest {

    private static List<String> names(DeclaredIndexes declared, Predicate<IndexModel> which) {
        return declared.indexes().stream().filter(which).map(index -> index.getOptions().getName()).toList();
    }

    @Test
    @DisplayName("alert rule: every index keeps the name it has in the databases that already exist")
    void alertRuleIndexes() {
        AlertRuleIndexes declared = new AlertRuleIndexes();

        assertEquals(AlertRuleMongoRepositoryAdapter.COLLECTION_NAME, declared.collection());
        assertEquals(List.of("organisationId_1_name_1", "status_1"), names(declared, index -> true));
        assertEquals(List.of("organisationId_1_name_1"), names(declared, index -> index.getOptions().isUnique()));
    }

    @Test
    @DisplayName("alert: every index keeps the name it has in the databases that already exist")
    void alertIndexes() {
        AlertIndexes declared = new AlertIndexes();

        assertEquals(AlertMongoRepositoryAdapter.COLLECTION_NAME, declared.collection());
        assertEquals(List.of("organisationId_1_checkId_1_open", "organisationId_1_status_1_openedAt_-1", "status_1", "organisationId_1_status_1_resolvedAt_-1", "organisationId_1_openedAt_-1__id_-1"), names(declared, index -> true));
        assertEquals(List.of("organisationId_1_checkId_1_open"), names(declared, index -> index.getOptions().isUnique()));
        assertEquals(List.of("organisationId_1_checkId_1_open"), names(declared, index -> index.getOptions().getPartialFilterExpression() != null));
    }

    @Test
    @DisplayName("maintenance window: every index keeps the name it has in the databases that already exist")
    void maintenanceWindowIndexes() {
        MaintenanceWindowIndexes declared = new MaintenanceWindowIndexes();

        assertEquals(MaintenanceWindowMongoRepositoryAdapter.COLLECTION_NAME, declared.collection());
        assertEquals(List.of("organisationId_1_status_1_endsAt_1"), names(declared, index -> true));
        assertEquals(List.of(), names(declared, index -> index.getOptions().isUnique()));
    }
}
