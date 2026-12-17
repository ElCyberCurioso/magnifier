package com.magnifier.ui;

import com.magnifier.engine.Category;
import com.magnifier.engine.Confidence;
import com.magnifier.engine.DetectionPattern;
import com.magnifier.engine.Finding;
import com.magnifier.engine.FindingFilter;
import com.magnifier.engine.PatternRegistry;
import com.magnifier.engine.ScanConfig;
import com.magnifier.engine.SearchMatcher;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.io.File;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * The Magnifier suite tab: a toolbar (confidence filter, search, passive toggle, exports,
 * clear), a per-category set of findings tables, and a patterns editor. Pure Swing; holds
 * no Burp types so it can be built and reasoned about independently of the extension wiring.
 */
public class MagnifierTab {

    private final PatternRegistry registry;
    private final ScanConfig config;

    private final JPanel root = new JPanel(new BorderLayout());
    private final JTabbedPane categoryTabs = new JTabbedPane();
    private final FindingsTableModel allModel = new FindingsTableModel();
    private final Map<Category, FindingsTableModel> categoryModels = new EnumMap<>(Category.class);

    private final JComboBox<Confidence> minConfidenceBox = new JComboBox<>(Confidence.values());
    private final JTextField searchField = new JTextField(20);
    private final JCheckBox regexBox = new JCheckBox("Regex");
    private final JComboBox<FindingFilter.ScopeMode> scopeBox = new JComboBox<>(FindingFilter.ScopeMode.values());
    private final JCheckBox passiveBox = new JCheckBox("Passive scan");
    private final JLabel countLabel = new JLabel("0 findings");
    private final JProgressBar progressBar = new JProgressBar();
    private final JLabel progressLabel = new JLabel();
    private Color defaultSearchBg;

    private final PatternTableModel patternModel = new PatternTableModel();

    private List<Finding> master = new ArrayList<>();
    private Predicate<String> scopeChecker = s -> true;

    private Consumer<File> onExportExcel = f -> {};
    private Consumer<File> onExportCsv = f -> {};
    private Runnable onClear = () -> {};
    private Runnable onPatternsChanged = () -> {};
    private Runnable onConfigChanged = () -> {};

    public MagnifierTab(PatternRegistry registry, ScanConfig config) {
        this.registry = registry;
        this.config = config;
        build();
        refreshPatternModel();
    }

    public JComponent getComponent() {
        return root;
    }

    // ---- callbacks set by the extension ----
    public void setOnExportExcel(Consumer<File> c) { this.onExportExcel = c; }
    public void setOnExportCsv(Consumer<File> c) { this.onExportCsv = c; }
    public void setOnClear(Runnable r) { this.onClear = r; }
    public void setOnPatternsChanged(Runnable r) { this.onPatternsChanged = r; }
    public void setOnConfigChanged(Runnable r) { this.onConfigChanged = r; }

    /** Injected by the extension so the panel can filter by Burp's scope without importing Burp. */
    public void setScopeChecker(Predicate<String> inScope) {
        this.scopeChecker = inScope == null ? s -> true : inScope;
    }

    /** Shows an indeterminate progress bar + "Analizando N…" while pending &gt; 0; hides at 0 (EDT-safe). */
    public void setPending(int pending) {
        Runnable task = () -> {
            boolean busy = pending > 0;
            progressBar.setVisible(busy);
            progressBar.setIndeterminate(busy);
            progressLabel.setVisible(busy);
            if (busy) {
                progressLabel.setText("Analizando " + pending + "…");
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    /** Replace the full finding set and re-render with the current filters (EDT-safe). */
    public void showFindings(List<Finding> findings) {
        Runnable task = () -> {
            this.master = new ArrayList<>(findings);
            applyFilters();
        };
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    public void refreshPatterns() {
        if (SwingUtilities.isEventDispatchThread()) {
            refreshPatternModel();
        } else {
            SwingUtilities.invokeLater(this::refreshPatternModel);
        }
    }

    private void build() {
        JTabbedPane outer = new JTabbedPane();
        outer.addTab("Findings", buildFindingsPanel());
        outer.addTab("Patterns", buildPatternsPanel());
        root.add(outer, BorderLayout.CENTER);
    }

    private JComponent buildFindingsPanel() {
        JPanel panel = new JPanel(new BorderLayout());

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        toolbar.add(new JLabel("Min confidence:"));
        minConfidenceBox.setSelectedItem(config.getMinConfidence());
        minConfidenceBox.addActionListener(e -> {
            config.setMinConfidence((Confidence) minConfidenceBox.getSelectedItem());
            applyFilters();
            onConfigChanged.run();
        });
        toolbar.add(minConfidenceBox);

        toolbar.add(new JLabel("Search:"));
        searchField.getDocument().addDocumentListener(new SimpleDocListener(this::applyFilters));
        defaultSearchBg = searchField.getBackground();
        searchField.setToolTipText("Glob: * y ? (p.ej. *.ejemplo.com). Marca \"Regex\" para expresiones regulares.");
        toolbar.add(searchField);

        regexBox.addActionListener(e -> applyFilters());
        toolbar.add(regexBox);

        toolbar.add(new JLabel("Scope:"));
        scopeBox.setSelectedItem(FindingFilter.ScopeMode.ALL);
        scopeBox.addActionListener(e -> applyFilters());
        toolbar.add(scopeBox);

        passiveBox.setSelected(config.isPassiveEnabled());
        passiveBox.addActionListener(e -> {
            config.setPassiveEnabled(passiveBox.isSelected());
            onConfigChanged.run();
        });
        toolbar.add(passiveBox);

        JButton excel = new JButton("Export Excel");
        excel.addActionListener(e -> chooseSaveFile("magnifier.xlsx", onExportExcel));
        toolbar.add(excel);

        JButton csv = new JButton("Export CSV");
        csv.addActionListener(e -> chooseSaveFile("magnifier.csv", onExportCsv));
        toolbar.add(csv);

        JButton clear = new JButton("Clear");
        clear.addActionListener(e -> {
            int ok = JOptionPane.showConfirmDialog(root, "Clear all findings?", "Magnifier",
                    JOptionPane.OK_CANCEL_OPTION);
            if (ok == JOptionPane.OK_OPTION) {
                onClear.run();
            }
        });
        toolbar.add(clear);
        toolbar.add(countLabel);

        progressBar.setVisible(false);
        progressBar.setPreferredSize(new Dimension(120, 16));
        progressLabel.setVisible(false);
        toolbar.add(progressBar);
        toolbar.add(progressLabel);

        panel.add(toolbar, BorderLayout.NORTH);

        categoryTabs.addTab("All", tableFor(allModel));
        for (Category c : Category.values()) {
            FindingsTableModel m = new FindingsTableModel();
            categoryModels.put(c, m);
            categoryTabs.addTab(c.name(), tableFor(m));
        }
        panel.add(categoryTabs, BorderLayout.CENTER);
        return panel;
    }

    private JScrollPane tableFor(FindingsTableModel model) {
        JTable table = new JTable(model);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setAutoCreateRowSorter(true);
        return new JScrollPane(table);
    }

    private JComponent buildPatternsPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        JTable table = new JTable(patternModel);
        table.setAutoCreateRowSorter(true);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton add = new JButton("Add pattern");
        add.addActionListener(e -> showAddPatternDialog());
        JButton remove = new JButton("Remove selected");
        remove.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row < 0) {
                return;
            }
            int modelRow = table.convertRowIndexToModel(row);
            DetectionPattern p = patternModel.at(modelRow);
            if (p.isBuiltIn()) {
                JOptionPane.showMessageDialog(root,
                        "Built-in patterns can't be removed. Disable it with the Enabled checkbox instead.");
                return;
            }
            registry.remove(p.getName());
            refreshPatternModel();
            onPatternsChanged.run();
        });
        buttons.add(add);
        buttons.add(remove);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private void showAddPatternDialog() {
        JTextField name = new JTextField(20);
        JComboBox<Category> cat = new JComboBox<>(Category.values());
        cat.setSelectedItem(Category.CUSTOM);
        JComboBox<Confidence> conf = new JComboBox<>(Confidence.values());
        conf.setSelectedItem(Confidence.MEDIUM);
        JTextField regex = new JTextField(30);

        JPanel form = new JPanel(new GridLayout(0, 2, 4, 4));
        form.add(new JLabel("Name:"));
        form.add(name);
        form.add(new JLabel("Category:"));
        form.add(cat);
        form.add(new JLabel("Confidence:"));
        form.add(conf);
        form.add(new JLabel("Regex:"));
        form.add(regex);

        while (true) {
            int result = JOptionPane.showConfirmDialog(root, form, "Add pattern",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (result != JOptionPane.OK_OPTION) {
                return;
            }
            String nm = name.getText().trim();
            String rx = regex.getText();
            if (nm.isEmpty()) {
                JOptionPane.showMessageDialog(root, "Name is required.");
                continue;
            }
            if (registry.contains(nm)) {
                JOptionPane.showMessageDialog(root, "A pattern named '" + nm + "' already exists.");
                continue;
            }
            Optional<String> err = PatternRegistry.validateRegex(rx);
            if (err.isPresent()) {
                JOptionPane.showMessageDialog(root, "Invalid regex: " + err.get());
                continue;
            }
            registry.add(new DetectionPattern(nm, (Category) cat.getSelectedItem(), rx,
                    (Confidence) conf.getSelectedItem(), true, false));
            refreshPatternModel();
            onPatternsChanged.run();
            return;
        }
    }

    private void chooseSaveFile(String suggestedName, Consumer<File> sink) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(suggestedName));
        if (chooser.showSaveDialog(root) == JFileChooser.APPROVE_OPTION) {
            sink.accept(chooser.getSelectedFile());
        }
    }

    private void applyFilters() {
        Confidence min = config.getMinConfidence();
        FindingFilter.ScopeMode scopeMode = (FindingFilter.ScopeMode) scopeBox.getSelectedItem();

        String rawQuery = searchField.getText() == null ? "" : searchField.getText().trim();
        SearchMatcher matcher = SearchMatcher.compile(rawQuery, regexBox.isSelected());
        // Signal an invalid regex by tinting the search field; show no rows until it's fixed.
        searchField.setBackground(matcher.isValid() ? defaultSearchBg : new Color(0xFF, 0xD6, 0xD6));

        List<Finding> visible = new ArrayList<>();
        if (matcher.isValid()) {
            for (Finding f : master) {
                if (severity(f.getConfidence()) < severity(min)) {
                    continue;
                }
                if (!FindingFilter.matchesScope(f, scopeMode, scopeChecker)) {
                    continue;
                }
                if (!rawQuery.isEmpty() && !FindingFilter.matchesSearch(f, matcher)) {
                    continue;
                }
                visible.add(f);
            }
        }

        allModel.setRows(visible);
        for (Category c : Category.values()) {
            List<Finding> subset = new ArrayList<>();
            for (Finding f : visible) {
                if (f.getCategory() == c) {
                    subset.add(f);
                }
            }
            categoryModels.get(c).setRows(subset);
        }
        updateTabTitles(visible);
        countLabel.setText(visible.size() + " findings");
    }

    private void updateTabTitles(List<Finding> visible) {
        categoryTabs.setTitleAt(0, "All (" + visible.size() + ")");
        int index = 1;
        for (Category c : Category.values()) {
            long n = visible.stream().filter(f -> f.getCategory() == c).count();
            categoryTabs.setTitleAt(index++, c.name() + " (" + n + ")");
        }
    }

    private static int severity(Confidence c) {
        return switch (c) {
            case HIGH -> 3;
            case MEDIUM -> 2;
            case LOW -> 1;
        };
    }

    private void refreshPatternModel() {
        patternModel.setRows(registry.all());
    }

    /** Table model for the patterns editor; the Enabled column is an editable checkbox. */
    private class PatternTableModel extends AbstractTableModel {
        private final String[] cols = {"Name", "Category", "Confidence", "Regex", "Enabled", "Built-in"};
        private List<DetectionPattern> rows = new ArrayList<>();

        void setRows(List<DetectionPattern> r) {
            this.rows = new ArrayList<>(r);
            fireTableDataChanged();
        }

        DetectionPattern at(int row) {
            return rows.get(row);
        }

        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }

        @Override
        public Class<?> getColumnClass(int c) {
            return c == 4 || c == 5 ? Boolean.class : String.class;
        }

        @Override
        public boolean isCellEditable(int r, int c) {
            return c == 4; // only Enabled is editable
        }

        @Override
        public Object getValueAt(int r, int c) {
            DetectionPattern p = rows.get(r);
            return switch (c) {
                case 0 -> p.getName();
                case 1 -> p.getCategory().name();
                case 2 -> p.getConfidence().name();
                case 3 -> p.getRegex();
                case 4 -> p.isEnabled();
                case 5 -> p.isBuiltIn();
                default -> "";
            };
        }

        @Override
        public void setValueAt(Object value, int r, int c) {
            if (c == 4 && value instanceof Boolean b) {
                DetectionPattern p = rows.get(r);
                registry.setEnabled(p.getName(), b);
                p.setEnabled(b);
                onPatternsChanged.run();
            }
        }
    }

    /** Minimal DocumentListener that runs one callback on any change. */
    private static final class SimpleDocListener implements javax.swing.event.DocumentListener {
        private final Runnable onChange;

        SimpleDocListener(Runnable onChange) {
            this.onChange = onChange;
        }

        @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { onChange.run(); }
        @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { onChange.run(); }
        @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { onChange.run(); }
    }
}
