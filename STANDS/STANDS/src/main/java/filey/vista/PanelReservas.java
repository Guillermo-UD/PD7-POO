package filey.vista;

import filey.controlador.ControladorFiley;
import filey.modelo.datos.Reserva;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.List;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;

public final class PanelReservas extends PanelBase {
    private final JTextField campoId = new JTextField(5);
    private final JTextField campoEditorial = new JTextField(5);
    private final JTextField campoStand = new JTextField(5);
    private final JTextField campoFecha = new JTextField(LocalDate.now().toString(), 10);
    private final JTextField campoVencimiento = new JTextField(10);
    private final JTextField campoLimiteLiquidacion = new JTextField(10);
    private final DefaultTableModel modelo = crearModelo("ID", "Editorial", "Stand", "Creada", "Vence",
            "Liquidar antes de", "Total", "Abonado", "Pendiente", "% pagado", "Estado");
    private final JTable tabla = new JTable(modelo);

    public PanelReservas(ControladorFiley controlador) {
        super(controlador);
        JButton botonCrear = new JButton("Crear reserva");
        JButton botonVencimiento = new JButton("Cambiar vencimiento");
        JButton botonLimiteLiquidacion = new JButton("cambiar fecha de liquidacion");
        JButton botonCancelar = new JButton("Cancelar reserva");
        JButton botonRevisar = new JButton("Revisar fechas");
        JButton botonLimpiar = new JButton("Limpiar");

        JPanel arriba = new JPanel();
        arriba.setLayout(new BoxLayout(arriba, BoxLayout.Y_AXIS));
        arriba.add(fila(new JLabel("ID reserva:"), campoId, new JLabel("ID editorial:"), campoEditorial,
                new JLabel("ID stand:"), campoStand, new JLabel("Fecha (AAAA-MM-DD):"), campoFecha));
        arriba.add(fila(new JLabel("Nuevo vencimiento:"), campoVencimiento, botonVencimiento,
                new JLabel("Liquidar antes de:"), campoLimiteLiquidacion, botonLimiteLiquidacion));
        arriba.add(fila(botonCrear, botonCancelar, botonRevisar, botonLimpiar));
        add(arriba, BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);

        botonCrear.addActionListener(e -> ejecutar(() -> controlador.crearReserva(
                Entradas.entero(campoEditorial.getText(), "ID editorial"),
                Entradas.entero(campoStand.getText(), "ID stand"),
                Entradas.fecha(campoFecha.getText(), "Fecha"))));
        botonVencimiento.addActionListener(e -> ejecutar(() -> controlador.cambiarVencimiento(
                Entradas.entero(campoId.getText(), "ID reserva"),
                Entradas.fecha(campoVencimiento.getText(), "Nuevo vencimiento"))));
        botonLimiteLiquidacion.addActionListener(e -> ejecutar(() -> controlador.cambiarLimiteLiquidacion(
                Entradas.entero(campoId.getText(), "ID reserva"),
                Entradas.fecha(campoLimiteLiquidacion.getText(), "Liquidar antes de"))));
        botonCancelar.addActionListener(e -> {
            if (JOptionPane.showConfirmDialog(this, "¿Cancelar la reserva " + campoId.getText().strip() + "?",
                    "Confirmar", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                ejecutar(() -> controlador.cancelarReserva(Entradas.entero(campoId.getText(), "ID reserva")));
            }
        });
        botonRevisar.addActionListener(e -> ejecutar(
                () -> controlador.revisarFechas(Entradas.fecha(campoFecha.getText(), "Fecha"))));
        botonLimpiar.addActionListener(e -> limpiar());

        tabla.getSelectionModel().addListSelectionListener(e -> {
            int fila = tabla.getSelectedRow();
            List<Reserva> reservas = controlador.consultarReservas();
            if (!e.getValueIsAdjusting() && fila >= 0 && fila < reservas.size()) {
                Reserva r = reservas.get(fila); // la tabla se llena en el mismo orden que la lista
                campoId.setText(String.valueOf(r.getId()));
                campoEditorial.setText(String.valueOf(r.getEditorial().getId()));
                campoStand.setText(String.valueOf(r.getStand().getId()));
                campoVencimiento.setText(r.getVencimiento().toString());
                campoLimiteLiquidacion.setText(r.getLimiteLiquidacion().toString());
            }
        });
        refrescar();
    }

    private void limpiar() {
        campoId.setText("");
        campoEditorial.setText("");
        campoStand.setText("");
        campoVencimiento.setText("");
        campoLimiteLiquidacion.setText("");
        campoFecha.setText(LocalDate.now().toString());
        tabla.clearSelection();
    }

    @Override
    public void refrescar() {
        modelo.setRowCount(0);
        for (Reserva r : controlador.consultarReservas()) {
            modelo.addRow(new Object[] {r.getId(), r.getEditorial().getNombre(), r.getStand().getId(),
                    r.getFechaCreacion(), r.getVencimiento(), r.getLimiteLiquidacion(), r.getPrecioTotal(),
                    r.getAbonado(), r.getPendiente(), r.getPorcentajePagado() + "%",
                    r.isVencida() ? "VENCIDA" : r.getStand().getEstado()});
        }
    }
}
