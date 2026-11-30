package view;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;

/**
 * Colors and small helpers shared by the data screens (login, ranking, match history).
 *
 * These screens contain Vietnamese text, which the two pixel fonts cannot draw,
 * so they use the system sans-serif font and keep the pixel look through colors and borders.
 * Only ASCII titles (LUDO, RANKING, HISTORY) use the KA1 pixel font.
 */
final class UiKit {

    static final Color NAVY = Theme.BACKGROUND;
    static final Color PANEL = new Color(12, 34, 62);
    static final Color PANEL_ALT = new Color(16, 42, 74);
    static final Color EDGE = new Color(65, 95, 135);
    static final Color TEXT = new Color(228, 238, 252);
    static final Color MUTED = new Color(150, 172, 204);
    static final Color GOOD = new Color(110, 231, 160);
    static final Color BAD = Theme.ERROR;
    static final Color GOLD = new Color(255, 200, 60);
    static final Color SILVER = new Color(205, 214, 228);
    static final Color BRONZE = new Color(214, 142, 92);

    private UiKit() {
    }

    static Font font(int size) {
        return new Font("SansSerif", Font.PLAIN, size);
    }

    static Font bold(int size) {
        return new Font("SansSerif", Font.BOLD, size);
    }

    /** A normal window that only closes itself (the menu keeps running). */
    static JFrame childFrame(String title, int w, int h) {
        JFrame frame = new JFrame(title);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        ImageIcon logo = new ImageIcon(Theme.LOGO_PATH);
        if (logo.getIconWidth() > 0) frame.setIconImage(logo.getImage());
        frame.setSize(w, h);
        frame.setLocationRelativeTo(null);
        return frame;
    }

    static JLabel label(String text, int size, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font(size));
        l.setForeground(color);
        return l;
    }

    static void styleField(JTextField f) {
        f.setFont(font(20));
        f.setBackground(Color.WHITE);
        f.setForeground(new Color(20, 28, 44));
        f.setCaretColor(new Color(20, 28, 44));
        f.setBorder(new CompoundBorder(new LineBorder(new Color(20, 28, 44), 3), new EmptyBorder(4, 10, 4, 10)));
    }

    // ------------------------------------------------------------------ tables

    static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    static void styleTable(JTable table) {
        table.setFont(font(16));
        table.setRowHeight(34);
        table.setForeground(TEXT);
        table.setBackground(PANEL);
        table.setGridColor(new Color(30, 54, 88));
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionBackground(Theme.ACCENT);
        table.setSelectionForeground(new Color(20, 28, 44));
        table.setFillsViewportHeight(true);
        table.setFocusable(false);

        DefaultTableCellRenderer body = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                           boolean focus, int row, int col) {
                super.getTableCellRendererComponent(t, value, selected, false, row, col);
                setBorder(new EmptyBorder(0, 12, 0, 12));
                if (!selected) {
                    setBackground(row % 2 == 0 ? PANEL : PANEL_ALT);
                    setForeground(TEXT);
                }
                return this;
            }
        };
        table.setDefaultRenderer(Object.class, body);

        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(100, 40));
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                           boolean focus, int row, int col) {
                super.getTableCellRendererComponent(t, value, false, false, row, col);
                setBackground(new Color(24, 48, 84));
                setForeground(Theme.ACCENT);
                setFont(bold(15));
                setBorder(new CompoundBorder(
                        new javax.swing.border.MatteBorder(0, 0, 3, 0, Theme.ACCENT), new EmptyBorder(0, 12, 0, 12)));
                setHorizontalAlignment(col == 0 ? SwingConstants.CENTER : SwingConstants.LEFT);
                return this;
            }
        });
    }

    static JScrollPane scroll(JTable table) {
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(new LineBorder(EDGE, 3));
        sp.getViewport().setBackground(PANEL);
        return sp;
    }

    /** Centers the text of one table column. */
    static void center(JTable table, int column) {
        DefaultTableCellRenderer base = (DefaultTableCellRenderer) table.getDefaultRenderer(Object.class);
        table.getColumnModel().getColumn(column).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                           boolean focus, int row, int col) {
                Component c = base.getTableCellRendererComponent(t, value, selected, false, row, col);
                ((JLabel) c).setHorizontalAlignment(SwingConstants.CENTER);
                return c;
            }
        });
    }
}
