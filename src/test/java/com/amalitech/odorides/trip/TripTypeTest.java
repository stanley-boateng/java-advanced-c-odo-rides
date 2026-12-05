package com.amalitech.odorides.trip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.amalitech.odorides.SettlementException;
import org.junit.jupiter.api.Test;

class TripTypeTest {

  @Test
  void fromCode_ReturnsType_WhenCodeKnown() {
    TripType result = TripType.fromCode("POOL");

    assertEquals(TripType.POOL, result);
  }

  @Test
  void fromCode_Throws_WhenCodeUnknown() {
    var result = assertThrows(SettlementException.class, () -> TripType.fromCode("DELIVERY"));

    assertTrue(result.getMessage().contains("DELIVERY"));
  }
}
