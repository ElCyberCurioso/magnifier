package com.magnifier.ui;

import com.magnifier.engine.Category;
import com.magnifier.engine.Confidence;
import com.magnifier.engine.Finding;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FindingsTableModelTest {

    private Finding f(Category cat, String value, Confidence conf) {
        return new Finding(cat, value, "pat", conf, Finding.Source.RESPONSE, "h", "GET", "u");
    }

    @Test
    void rowCountMatchesSetRows() {
        FindingsTableModel m = new FindingsTableModel();
        m.setRows(List.of(
                f(Category.URL, "a", Confidence.LOW),
                f(Category.PII, "b", Confidence.MEDIUM),
                f(Category.API_KEY, "c", Confidence.HIGH)));
        assertEquals(3, m.getRowCount());
    }

    @Test
    void confidenceColumnReflectsFinding() {
        FindingsTableModel m = new FindingsTableModel();
        m.setRows(List.of(f(Category.API_KEY, "c", Confidence.HIGH)));
        Object v = m.getValueAt(0, FindingsTableModel.COL_CONFIDENCE);
        assertEquals("HIGH", v.toString());
    }

    @Test
    void atReturnsTheFindingForRow() {
        Finding second = f(Category.PII, "b", Confidence.MEDIUM);
        FindingsTableModel m = new FindingsTableModel();
        m.setRows(List.of(f(Category.URL, "a", Confidence.LOW), second));
        assertSame(second, m.at(1));
    }

    @Test
    void hasEightColumns() {
        assertEquals(8, new FindingsTableModel().getColumnCount());
    }
}
