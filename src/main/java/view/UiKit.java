package view;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;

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
        int pxSize = Math.max(20, size + 6);
        JLabel l = new JLabel(text) {
            @Override
            public Dimension getPreferredSize() {
                String t = getText();
                int w = PixelFont.getInstance().width(pxSize, t == null ? "" : t) + 12;
                return new Dimension(Math.max(40, w), Math.max(26, pxSize + 6));
            }

            @Override
            protected void paintComponent(Graphics g) {
                String t = getText();
                if (t == null || t.isEmpty()) return;
                Graphics2D g2d = (Graphics2D) g.create();
                PixelFont.getInstance().draw(g2d, t, 0, getHeight() / 2, pxSize, getForeground());
                g2d.dispose();
            }
        };
        l.setForeground(color);
        return l;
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

    static class PixelTableCellRenderer extends DefaultTableCellRenderer {
        private final int pxSize;
        private final int align;

        PixelTableCellRenderer(int pxSize, int align) {
            this.pxSize = pxSize;
            this.align = align;
        }

        @Override
        protected void paintComponent(Graphics g) {
            String value = getText();
            setText("");
            super.paintComponent(g);
            setText(value);

            if (value == null || value.isEmpty()) return;
            Graphics2D g2d = (Graphics2D) g.create();
            PixelFont font = PixelFont.getInstance();
            int pad = 12;
            int drawX = (align == SwingConstants.CENTER)
                    ? (getWidth() - font.width(pxSize, value)) / 2
                    : pad;
            font.draw(g2d, value, Math.max(4, drawX), getHeight() / 2, pxSize, getForeground());
            g2d.dispose();
        }
    }

    static void styleTable(JTable table) {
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

        DefaultTableCellRenderer body = new PixelTableCellRenderer(22, SwingConstants.LEFT) {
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
        header.setDefaultRenderer(new PixelTableCellRenderer(22, SwingConstants.LEFT) {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                           boolean focus, int row, int col) {
                super.getTableCellRendererComponent(t, value, false, false, row, col);
                setBackground(new Color(24, 48, 84));
                setForeground(Theme.ACCENT);
                setBorder(new CompoundBorder(
                        new javax.swing.border.MatteBorder(0, 0, 3, 0, Theme.ACCENT), new EmptyBorder(0, 12, 0, 12)));
                return this;
            }
        });
    }

    static JScrollPane scroll(JTable table) {
        JScrollPane sp = new JScrollPane(table) {
            @Override
            public void paint(Graphics g) {
                Graphics2D g2d = (Graphics2D) g.create();

                g2d.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_OFF
                );

                int w = getWidth();
                int h = getHeight();

                g2d.clip(PixelRoundButton.roundArea(
                        0, 0, w, h, 4));

                super.paint(g2d);

                java.awt.geom.Area border =
                        PixelRoundButton.roundArea(0, 0, w, h, 4);

                border.subtract(
                        PixelRoundButton.roundArea(
                                3, 3, w - 6, h - 6, 2));

                g2d.setColor(EDGE);
                g2d.fill(border);

                g2d.dispose();
            }
        };

        sp.setOpaque(false);
        sp.setBorder(new EmptyBorder(3, 3, 3, 3));
        sp.getViewport().setBackground(PANEL);

        return sp;
    }

    /** Centers the text of one table column. */
    static void center(JTable table, int column) {
        table.getColumnModel().getColumn(column).setCellRenderer(new PixelTableCellRenderer(22, SwingConstants.CENTER) {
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
        });
    }
}
