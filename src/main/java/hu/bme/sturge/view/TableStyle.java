package hu.bme.sturge.view;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import java.awt.Component;
import java.awt.Dimension;
import java.util.function.IntPredicate;

/**
 * The one table look shared by History and Deadlines: tall rows, horizontal hairlines only,
 * the accent wash for selection, and a quiet header that shows the sort direction.
 * Written once here so the two tables cannot drift apart.
 */
public final class TableStyle {

    private TableStyle() {
    }

    /**
     * @param rightAligned which model columns hold numbers; their header is right-aligned
     *                     to sit above the numbers, as in any spreadsheet
     */
    public static void apply(JTable table, IntPredicate rightAligned) {
        table.setRowHeight(44);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(Theme.RULE);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setBackground(Theme.PAPER);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setSelectionBackground(Theme.ACCENT_SOFT);
        table.setSelectionForeground(Theme.INK);
        table.setFocusable(false);

        JTableHeader header = table.getTableHeader();
        header.setDefaultRenderer(new HeaderCell(rightAligned));
        header.setReorderingAllowed(false);
        header.setBackground(Theme.PAPER);
        header.setPreferredSize(new Dimension(0, 36));
    }

    /** Header cells: small, medium weight, secondary ink, one hairline underneath. */
    private static final class HeaderCell extends JLabel implements TableCellRenderer {
        private final IntPredicate rightAligned;

        HeaderCell(IntPredicate rightAligned) {
            this.rightAligned = rightAligned;
            setFont(Theme.sans(Theme.Weight.MEDIUM, Theme.SMALL));
            setForeground(Theme.INK_2);
            setOpaque(true);
            setBackground(Theme.PAPER);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.RULE),
                    BorderFactory.createEmptyBorder(0, 0, 0, 12)));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            // Show which column is sorted, and which way, with a small arrow after its name.
            int modelColumn = table.convertColumnIndexToModel(column);
            String arrow = "";
            var sorter = table.getRowSorter();
            if (sorter != null && !sorter.getSortKeys().isEmpty()
                    && sorter.getSortKeys().get(0).getColumn() == modelColumn) {
                arrow = sorter.getSortKeys().get(0).getSortOrder() == SortOrder.ASCENDING ? "  ↑" : "  ↓";
            }
            setText(value + arrow);
            setHorizontalAlignment(rightAligned.test(modelColumn) ? SwingConstants.RIGHT : SwingConstants.LEFT);
            return this;
        }
    }
}
