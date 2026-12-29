package com.bankreconcile;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BankreconcileApplicationTests extends PostgresTestSupport {
    @Test void isolatedContextStartsWithOnlyTheAdmin() {
        assertThat(auth.getAllUsers()).extracting(user -> user.username()).containsExactly("testadmin");
    }
}
