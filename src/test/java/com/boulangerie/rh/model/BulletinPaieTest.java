package com.boulangerie.rh.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class BulletinPaieTest {

    @Test
    void grossIsBasePlusPrimes_andNetFollows() {
        HeuresPaieDetail detail = new HeuresPaieDetail().setPrimes(new BigDecimal("12000")).setMinutesHs15(480);

        BulletinPaie b = new BulletinPaie()
                .setRetenues(new BigDecimal("2000"))
                .definirSalaire(new BigDecimal("300000"), detail);
        b.recalculerNet();

        assertThat(b.getSalaireBrut()).isEqualByComparingTo("312000");
        assertThat(b.getNetAPayer()).isEqualByComparingTo("310000");
        assertThat(b.getHeures().getMinutesHs15()).isEqualTo(480);
    }
}