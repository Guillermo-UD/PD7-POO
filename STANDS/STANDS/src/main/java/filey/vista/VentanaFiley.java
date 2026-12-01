package filey.vista;

import javax.swing.JFrame;
import javax.swing.JTabbedPane;

import filey.controlador.ControladorFiley;


public final class VentanaFiley extends JFrame {
    public VentanaFiley(ControladorFiley controlador) {
        super("Sistema FILEY");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        JTabbedPane pestanas = new JTabbedPane();
        pestanas.addTab("Editoriales", new PanelEditoriales(controlador));
        pestanas.addTab("Stands", new PanelStands(controlador));
        pestanas.addTab("Reservas", new PanelReservas(controlador));
        pestanas.addTab("Pagos", new PanelPagos(controlador));
        pestanas.addTab("Estado de pagos", new PanelEstadoPagos(controlador));
        pestanas.addChangeListener(e -> ((PanelBase) pestanas.getSelectedComponent()).refrescar());
        add(pestanas);
        setSize(1100, 520);
        setLocationRelativeTo(null);
    }
}
