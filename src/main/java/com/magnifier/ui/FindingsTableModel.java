package com.magnifier.ui;

import com.magnifier.engine.Finding;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

/** Swing table model backing the findings tables (one instance per panel tab). */
public class FindingsTableModel extends AbstractTableModel {

    public static final int COL_VALUE = 0;
    public static final int COL_PATTERN = 1;
    public static final int COL_CONFIDENCE = 2;
    public static final int COL_SOURCE = 3;
    public static final int COL_HOST = 4;
    public static final int COL_METHOD = 5;
    public static final int COL_URL = 6;
    public static final int COL_COUNT = 7;

    private static final String[] COLUMNS = {
            "Value", "Pattern", "Confidence", "Source", "Host", "Method", "URL", "Count"
    };

    private List<Finding> rows = new ArrayList<>();

    public void setRows(List<Finding> findings) {
        this.rows = new ArrayList<>(findings);
        fireTableDataChanged();
    }

    public Finding at(int row) {
        return rows.get(row);
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        Finding f = rows.get(rowIndex);
        return switch (columnIndex) {
            case COL_VALUE -> f.getValue();
            case COL_PATTERN -> f.getPatternName();
            case COL_CONFIDENCE -> f.getConfidence().name();
            case COL_SOURCE -> f.getSource().name();
            case COL_HOST -> f.getHost();
            case COL_METHOD -> f.getMethod();
            case COL_URL -> f.getUrl();
            case COL_COUNT -> f.getCount();
            default -> "";
        };
    }
}
