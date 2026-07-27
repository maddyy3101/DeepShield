package com.deepshield.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class VideoRepositoryTest {
    @Autowired private VideoRepository videoRepository;

    @Test
    void reportsNoHashForEmptyRepository() {
        assertThat(videoRepository.existsByFileHash("missing-hash")).isFalse();
    }
}
