package view;

import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;

/**
 * Gives a JTable the same look as the rest of the game: pixel-font text,
 * dark blue rows, gold header line and a flat pixel scrollbar.
 */
final class PixelTableStyle {

    static final int ROW_H = 44;
    static final int HEADER_H = 48;

    private static final Color ROW_A = new Color(12, 34, 62);
    private static final Color ROW_B = new Color(16, 42, 74);
    private static final Color ROW_SELECTED = new Color(38, 66, 112);
    private static final Color ROW_LINE = new Color(22, 50, 86);
    private static final Color HEADER_FILL = new Color(22, 36, 64);
    private static final Color HEADER_TEXT = new Color(210, 235, 255);
    private static final Color BORDER = new Color(65, 95, 135);
    private static final Color SCROLL_TRACK = new Color(10, 22, 40);
    private static final Color SCROLL_THUMB = new Color(90, 110, 150);

    private static final Color GOLD = Theme.ACCENT;
    private static final Color SILVER = new Color(205, 215, 230);
    private static final Color BRONZE = new Color(205, 127, 80);

    private static final int TEXT_SCALE = 1;
    private static final int TEXT_SPACING = -14;
    private static final int TEXT_WORD_SPACING = 14;
    private static final int PAD_X = 16;

    private PixelTableStyle() {
    }

    /**
     * Styles the table and returns the scroll pane that holds it.
     *
     * @param medals      colour the first three rows' first column gold / silver / bronze
     * @param leftColumns column indexes whose text is left aligned (all others are centered)
     */
    static JScrollPane apply(JTable table, boolean medals, int... leftColumns) {
        Set<Integer> left = new HashSet<>();
        for (int c : leftColumns) left.add(c);

        table.setRowHeight(ROW_H);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setBackground(ROW_A);
        table.setFillsViewportHeight(true);
        table.setFocusable(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        CellRenderer body = new CellRenderer(false, medals, left);
        table.setDefaultRenderer(Object.class, body);
        table.setDefaultRenderer(Number.class, body);
        table.setDefaultRenderer(Boolean.class, body);

        JTableHeader header = table.getTableHeader();
        header.setDefaultRenderer(new CellRenderer(true, false, left));
        header.setReorderingAllowed(false);
        header.setResizingAllowed(false);
        header.setPreferredSize(new Dimension(100, HEADER_H));

        JScrollPane scroll = new JScrollPane(table,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER, 3));
        scroll.setBackground(ROW_A);
        scroll.getViewport().setBackground(ROW_A);

        JScrollBar bar = scroll.getVerticalScrollBar();
        bar.setUI(new PixelScrollBarUI());
        bar.setPreferredSize(new Dimension(16, 0));
        bar.setUnitIncrement(ROW_H);

        JPanel corner = new JPanel();
        corner.setBackground(HEADER_FILL);
        scroll.setCorner(JScrollPane.UPPER_RIGHT_CORNER, corner);
        return scroll;
    }

    /** Sets the widths of the columns, in order. */
    static void setColumnWidths(JTable table, int... widths) {
        for (int i = 0; i < widths.length && i < table.getColumnModel().getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    /** Turns a cell value into the text that is drawn. */
    private static String display(Object value) {
        if (value == null) return "";
        if (value instanceof Date) return new SimpleDateFormat("dd.MM.yy HH.mm").format((Date) value);
        if (value instanceof Boolean) return ((Boolean) value) ? "yes" : "no";
        return String.valueOf(value);
    }

    private static boolean pixelFontCanDraw(PixelFont font, String text) {
        for (char c : text.toCharArray()) {
            if (c != ' ' && !font.supports(c)) return false;
        }
        return true;
    }

    // ------------------------------------------------------------ renderer

    private static final class CellRenderer extends JComponent implements TableCellRenderer {
        private final boolean header;
        private final boolean medals;
        private final Set<Integer> leftColumns;

        private String text = "";
        private boolean selected;
        private int row;
        private int column;

        CellRenderer(boolean header, boolean medals, Set<Integer> leftColumns) {
            this.header = header;
            this.medals = medals;
            this.leftColumns = leftColumns;
            setOpaque(true);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            this.text = display(value);
            this.selected = isSelected && !header;
            this.row = row;
            this.column = column;
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2d = (Graphics2D) g.create();
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            int w = getWidth();
            int h = getHeight();

            Color bg = header ? HEADER_FILL : selected ? ROW_SELECTED : (row % 2 == 0 ? ROW_A : ROW_B);
            g2d.setColor(bg);
            g2d.fillRect(0, 0, w, h);

            if (header) {
                g2d.setColor(Theme.ACCENT);
                g2d.fillRect(0, h - 3, w, 3);
            } else {
                g2d.setColor(ROW_LINE);
                g2d.fillRect(0, h - 1, w, 1);
            }

            boolean alignLeft = !header && leftColumns.contains(column);
            Color fg = textColor();

            PixelFont font = PixelFont.getInstance();
            if (pixelFontCanDraw(font, text)) {
                int textW = font.getTextWidth(text, TEXT_SCALE, TEXT_SPACING, TEXT_WORD_SPACING);
                int x = alignLeft ? PAD_X : (w - textW) / 2;
                int y = (h - 32 * TEXT_SCALE) / 2;
                font.drawText(g2d, text, x, y, TEXT_SCALE, TEXT_SPACING, TEXT_WORD_SPACING, fg);
            } else {
                // the text has characters the pixel font does not know (symbols, accents...)
                g2d.setFont(new Font(Font.MONOSPACED, Font.BOLD, 16));
                FontMetrics fm = g2d.getFontMetrics();
                int x = alignLeft ? PAD_X : (w - fm.stringWidth(text)) / 2;
                g2d.setColor(fg);
                g2d.drawString(text, x, (h + fm.getAscent() - fm.getDescent()) / 2);
            }
            g2d.dispose();
        }

        private Color textColor() {
            if (header) return HEADER_TEXT;
            if (medals && column == 0) {
                if (row == 0) return GOLD;
                if (row == 1) return SILVER;
                if (row == 2) return BRONZE;
            }
            return selected ? Theme.ACCENT : Color.WHITE;
        }
    }

    // ------------------------------------------------------------ scrollbar

    private static final class PixelScrollBarUI extends BasicScrollBarUI {
        @Override
        protected JButton createDecreaseButton(int orientation) {
            return emptyButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return emptyButton();
        }

        private static JButton emptyButton() {
            JButton b = new JButton();
            Dimension zero = new Dimension(0, 0);
            b.setPreferredSize(zero);
            b.setMinimumSize(zero);
            b.setMaximumSize(zero);
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            g.setColor(SCROLL_TRACK);
            g.fillRect(r.x, r.y, r.width, r.height);
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            g.setColor(SCROLL_THUMB);
            g.fillRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4);
        }
    }
}