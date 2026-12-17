package com.magnifier.persist;

import burp.api.montoya.persistence.PersistedObject;
import com.magnifier.engine.Category;
import com.magnifier.engine.Confidence;
import com.magnifier.engine.DetectionPattern;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StoreTest {

    @Test
    void saveWritesJsonUnderTheStateKey() {
        PersistedObject po = mock(PersistedObject.class);
        MagnifierState s = new MagnifierState();
        s.getPatterns().add(new DetectionPattern("r", Category.CUSTOM, "x", Confidence.LOW, true, false));

        Store.save(po, s);

        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> val = ArgumentCaptor.forClass(String.class);
        verify(po).setString(key.capture(), val.capture());
        assertEquals(Store.STATE_KEY, key.getValue());
        assertTrue(val.getValue().contains("\"r\""));
    }

    @Test
    void loadParsesJsonFromTheStateKey() {
        PersistedObject po = mock(PersistedObject.class);
        MagnifierState original = new MagnifierState();
        original.getPatterns().add(new DetectionPattern("r", Category.CUSTOM, "x", Confidence.LOW, true, false));
        when(po.getString(Store.STATE_KEY)).thenReturn(StateJson.toJson(original));

        MagnifierState loaded = Store.load(po);

        assertEquals(1, loaded.getPatterns().size());
        assertEquals("r", loaded.getPatterns().get(0).getName());
    }

    @Test
    void loadWithNoStoredDataReturnsStateWithBuiltIns() {
        PersistedObject po = mock(PersistedObject.class);
        when(po.getString(Store.STATE_KEY)).thenReturn(null);

        MagnifierState loaded = Store.load(po);

        assertNotNull(loaded);
        assertFalse(loaded.getPatterns().isEmpty());
    }
}
