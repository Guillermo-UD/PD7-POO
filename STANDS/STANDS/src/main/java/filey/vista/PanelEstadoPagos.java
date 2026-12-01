package filey.vista;

import filey.controlador.ControladorFiley;
import filey.modelo.datos.Editorial;
import filey.modelo.datos.Reserva;
import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

public final class PanelEstadoPagos extends PanelBase {
    private static final String PAGOS_COMPLETOS = "Pagos completos";
    private static final String PAGOS_PENDIENTES = "Pagos pendientes";
    private final DefaultTableModel modeloCompletos = crearModeloEditoriales();
    private final DefaultTableModel modeloPendientes = crearModeloEditoriales();
    private final JTabbedPane listados = new JTabbedPane();

    public PanelEstadoPagos(ControladorFiley controlador) {
        super(controlador);
        listados.addTab(PAGOS_COMPLETOS, vistaListado(modeloCompletos));
        listados.addTab(PAGOS_PENDIENTES, vistaListado(modeloPendientes));
        add(listados, BorderLayout.CENTER);
        refrescar();
    }

    @Override
    public void refrescar() {
        modeloCompletos.setRowCount(0);
        modeloPendientes.setRowCount(0);

        Map<Integer, List<Reserva>> reservasPorEditorial = controlador.consultarReservas().stream()
                .collect(Collectors.groupingBy(reserva -> reserva.getEditorial().getId(),
                        TreeMap::new, Collectors.toList()));
        for (List<Reserva> reservas : reservasPorEditorial.values()) {
            agregarEditorial(reservas);
        }

        listados.setTitleAt(0, PAGOS_COMPLETOS + " (" + modeloCompletos.getRowCount() + ")");
        listados.setTitleAt(1, PAGOS_PENDIENTES + " (" + modeloPendientes.getRowCount() + ")");
    }

    private void agregarEditorial(List<Reserva> reservas) {
        Editorial editorial = reservas.get(0).getEditorial();
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal pendiente = BigDecimal.ZERO;
        int liquidadas = 0;
        int vencidas = 0;
        for (Reserva reserva : reservas) {
            BigDecimal saldo = reserva.getPendiente();
            total = total.add(reserva.getPrecioTotal());
            pendiente = pendiente.add(saldo);
            if (saldo.signum() == 0) {
                liquidadas++;
            }
            if (reserva.isVencida()) {
                vencidas++;
            }
        }

        DefaultTableModel modelo = liquidadas == reservas.size() ? modeloCompletos : modeloPendientes;
        modelo.addRow(new Object[] {editorial.getId(), editorial.getNombre(), reservas.size(), liquidadas,
                vencidas, total, total.subtract(pendiente), pendiente});
    }

    private static DefaultTableModel crearModeloEditoriales() {
        return crearModelo("ID editorial", "Editorial", "Reservas", "Liquidadas", "Vencidas",
                "Total", "Abonado", "Pendiente");
    }

    private static JScrollPane vistaListado(DefaultTableModel modelo) {
        JTable tabla = new JTable(modelo);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(240);
        return new JScrollPane(tabla);
    }
}
