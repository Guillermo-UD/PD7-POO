package filey.controlador;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import filey.modelo.datos.Editorial;
import filey.modelo.datos.EstadoStand;
import filey.modelo.datos.Pago;
import filey.modelo.datos.Reserva;
import filey.modelo.datos.Stand;
import filey.modelo.excepciones.FileyException;
import filey.modelo.negocio.SistemaFiley;
import filey.modelo.negocio.SistemaFiley.PagoRegistrado;
import filey.modelo.persistencia.RepositorioFiley;
import filey.modelo.persistencia.RepositorioFiley.ReservaGuardada;
import filey.modelo.persistencia.RepositorioFiley.StandGuardado;


public final class ControladorFiley {
    private final SistemaFiley sistema;
    private final RepositorioFiley repositorio;

    public ControladorFiley(SistemaFiley sistema, RepositorioFiley repositorio) {
        this.sistema = sistema;
        this.repositorio = repositorio;
    }

    @FunctionalInterface
    private interface Operacion {
        String ejecutar() throws SQLException;
    }


    private String intentar(String accion, Operacion operacion) {
        try {
            return operacion.ejecutar();
        } catch (FileyException | SQLException | IllegalArgumentException | IllegalStateException e) {
            return fallo(accion, e);
        }
    }

    private String fallo(String accion, Exception e) {
        if (e instanceof SQLException) {
            return "No se pudo " + accion + " (error de base de datos): " + e.getMessage();
        }
        return "No se pudo " + accion + ": " + e.getMessage();
    }


    public String cargarDesdeBaseDeDatos() {
        return intentar("cargar los datos", () -> {
            int totalPagos = 0;
            List<Editorial> editoriales = repositorio.cargarEditoriales();
            for (Editorial editorial : editoriales) {
                sistema.registrarEditorial(editorial);
            }
            List<StandGuardado> stands = repositorio.cargarStands();
            for (StandGuardado guardado : stands) {
                sistema.registrarStand(guardado.stand());
            }
            List<ReservaGuardada> reservas = repositorio.cargarReservas();
            for (ReservaGuardada r : reservas) {
                sistema.cargarReserva(r.id(), r.idEditorial(), r.idStand(), r.fechaCreacion(),
                        r.vencimiento(), r.limiteLiquidacion(), r.vencida(), r.pagos());
                totalPagos += r.pagos().size();
            }
          
            for (StandGuardado guardado : stands) {
                if ("BLOQUEADO".equals(guardado.estado())
                        && guardado.stand().getEstado() == EstadoStand.DISPONIBLE) {
                    sistema.bloquearStand(guardado.stand().getId());
                }
            }
            return "Datos cargados: " + editoriales.size() + " editoriales, " + stands.size()
                    + " stands, " + reservas.size() + " reservas, " + totalPagos + " pagos.";
        });
    }


    public String crearEditorial(int id, String nombre) {
        return intentar("crear la editorial", () -> {
            Editorial editorial = new Editorial(id, nombre);
            sistema.registrarEditorial(editorial);
            try {
                repositorio.insertarEditorial(editorial);
            } catch (SQLException | RuntimeException e) {
                sistema.eliminarEditorial(id);
                throw e;
            }
            return "Editorial " + id + " creada.";
        });
    }

    public List<Editorial> consultarEditoriales() {
        return sistema.consultarEditoriales();
    }

    public String listarEditoriales() {
        List<Editorial> lista = sistema.consultarEditoriales();
        if (lista.isEmpty()) {
            return "No hay editoriales registradas.";
        }
        StringBuilder texto = new StringBuilder();
        for (Editorial e : lista) {
            texto.append(String.format("  %-4d %s%n", e.getId(), e.getNombre()));
        }
        return texto.toString().stripTrailing();
    }

    public String buscarEditorial(int id) {
        return intentar("buscar la editorial", () -> {
            Editorial e = sistema.buscarEditorial(id);
            return "Editorial " + e.getId() + ": " + e.getNombre();
        });
    }

    public String editarEditorial(int id, String nuevoNombre) {
        return intentar("editar la editorial", () -> {
            Editorial editorial = sistema.buscarEditorial(id);
            String anterior = editorial.getNombre();
            sistema.editarEditorial(id, nuevoNombre);
            try {
                repositorio.actualizarEditorial(editorial);
            } catch (SQLException | RuntimeException e) {
                sistema.editarEditorial(id, anterior);
                throw e;
            }
            return "Editorial " + id + " actualizada: " + editorial.getNombre();
        });
    }

    public String eliminarEditorial(int id) {
        return intentar("eliminar la editorial", () -> {
            Editorial editorial = sistema.buscarEditorial(id);
            sistema.eliminarEditorial(id);
            try {
                repositorio.eliminarEditorial(id);
            } catch (SQLException | RuntimeException e) {
                sistema.registrarEditorial(editorial);
                throw e;
            }
            return "Editorial " + id + " eliminada.";
        });
    }

  
    public String crearStand(int id, BigDecimal ancho, BigDecimal largo, BigDecimal precioPorMetro) {
        return intentar("crear el stand", () -> {
            Stand stand = new Stand(id, ancho, largo, precioPorMetro);
            sistema.registrarStand(stand);
            try {
                repositorio.insertarStand(stand);
            } catch (SQLException | RuntimeException e) {
                sistema.eliminarStand(id);
                throw e;
            }
            return "Stand " + id + " creado. " + describir(stand);
        });
    }

    public List<Stand> consultarStands() {
        return sistema.consultarStands();
    }

    public List<Stand> consultarDisponibles() {
        return sistema.consultarDisponibles();
    }

    public String listarStands() {
        List<Stand> lista = sistema.consultarStands();
        if (lista.isEmpty()) {
            return "No hay stands registrados.";
        }
        StringBuilder texto = new StringBuilder();
        for (Stand s : lista) {
            texto.append("  ").append(describir(s)).append(System.lineSeparator());
        }
        return texto.toString().stripTrailing();
    }

    public String buscarStand(int id) {
        return intentar("buscar el stand", () -> describir(sistema.buscarStand(id)));
    }

    public String editarStand(int id, BigDecimal ancho, BigDecimal largo, BigDecimal precioPorMetro) {
        return intentar("editar el stand", () -> {
            Stand stand = sistema.buscarStand(id);
            BigDecimal anchoAnterior = stand.getAncho();
            BigDecimal largoAnterior = stand.getLargo();
            BigDecimal precioAnterior = stand.getPrecioPorMetroCuadrado();
            sistema.editarStand(id, ancho, largo, precioPorMetro);
            try {
                repositorio.actualizarStand(stand);
            } catch (SQLException | RuntimeException e) {
                sistema.editarStand(id, anchoAnterior, largoAnterior, precioAnterior);
                throw e;
            }
            return "Stand " + id + " actualizado. " + describir(stand);
        });
    }

    public String eliminarStand(int id) {
        return intentar("eliminar el stand", () -> {
            Stand stand = sistema.buscarStand(id);
            sistema.eliminarStand(id);
            try {
                repositorio.eliminarStand(id);
            } catch (SQLException | RuntimeException e) {
                sistema.registrarStand(stand);
                throw e;
            }
            return "Stand " + id + " eliminado.";
        });
    }

    public String bloquearStand(int id) {
        return intentar("bloquear el stand", () -> {
            Stand stand = sistema.buscarStand(id);
            sistema.bloquearStand(id);
            try {
                repositorio.actualizarStand(stand);
            } catch (SQLException | RuntimeException e) {
                sistema.desbloquearStand(id);
                throw e;
            }
            return "Stand " + id + " bloqueado.";
        });
    }

    public String desbloquearStand(int id) {
        return intentar("desbloquear el stand", () -> {
            Stand stand = sistema.buscarStand(id);
            sistema.desbloquearStand(id);
            try {
                repositorio.actualizarStand(stand);
            } catch (SQLException | RuntimeException e) {
                sistema.bloquearStand(id);
                throw e;
            }
            return "Stand " + id + " desbloqueado.";
        });
    }

    public String crearReserva(int idEditorial, int idStand, LocalDate fecha) {
        return intentar("crear la reserva", () -> {
            Reserva reserva = sistema.crearReserva(idEditorial, idStand, fecha);
            try {
                repositorio.insertarReserva(reserva);
            } catch (SQLException | RuntimeException e) {
                sistema.cancelarReserva(reserva.getId());
                throw e;
            }
            return "Reserva " + reserva.getId() + " creada. Total: $" + reserva.getPrecioTotal()
                    + ", vence el " + reserva.getVencimiento() + ".";
        });
    }

    public List<Reserva> consultarReservas() {
        return sistema.consultarReservas();
    }

    public String listarReservas() {
        List<Reserva> lista = sistema.consultarReservas();
        if (lista.isEmpty()) {
            return "No hay reservas registradas.";
        }
        StringBuilder texto = new StringBuilder();
        for (Reserva r : lista) {
            texto.append("  ").append(describir(r)).append(System.lineSeparator());
        }
        return texto.toString().stripTrailing();
    }

    public String buscarReserva(int id) {
        return intentar("buscar la reserva", () -> describir(sistema.buscarReserva(id)));
    }

    public String cambiarVencimiento(int idReserva, LocalDate nuevoVencimiento) {
        return intentar("cambiar el vencimiento", () -> {
            Reserva reserva = sistema.buscarReserva(idReserva);
            LocalDate anterior = reserva.getVencimiento();
            sistema.cambiarVencimiento(idReserva, nuevoVencimiento);
            try {
                repositorio.actualizarVencimiento(reserva);
            } catch (SQLException | RuntimeException e) {
                sistema.cambiarVencimiento(idReserva, anterior);
                throw e;
            }
            return "Reserva " + idReserva + ": nuevo vencimiento " + nuevoVencimiento + ".";
        });
    }

    public String cambiarLimiteLiquidacion(int idReserva, LocalDate nuevoLimite) {
        return intentar("cambiar el límite de liquidación", () -> {
            Reserva reserva = sistema.buscarReserva(idReserva);
            LocalDate anterior = reserva.getLimiteLiquidacion();
            sistema.cambiarLimiteLiquidacion(idReserva, nuevoLimite);
            try {
                repositorio.actualizarLimiteLiquidacion(reserva);
            } catch (SQLException | RuntimeException e) {
                sistema.cambiarLimiteLiquidacion(idReserva, anterior);
                throw e;
            }
            return "El nuevo límite de liquidación de la reserva " + idReserva + " es " + nuevoLimite + ".";
        });
    }

    public String cancelarReserva(int idReserva) {
        return intentar("cancelar la reserva", () -> {
            Reserva reserva = sistema.buscarReserva(idReserva);
            sistema.cancelarReserva(idReserva);
            try {
                repositorio.eliminarReserva(reserva);
            } catch (SQLException | RuntimeException e) {
                restaurar(reserva);
                throw e;
            }
            return "Reserva " + idReserva + " cancelada. El stand " + reserva.getStand().getId()
                    + " quedó " + reserva.getStand().getEstado() + ".";
        });
    }

    private void restaurar(Reserva reserva) {
        try {
            sistema.cargarReserva(reserva.getId(), reserva.getEditorial().getId(),
                    reserva.getStand().getId(), reserva.getFechaCreacion(), reserva.getVencimiento(),
                    reserva.getLimiteLiquidacion(), reserva.isVencida(), reserva.getPagos());
        } catch (FileyException ignorada) {
           
        }
    }


    public String revisarFechas(LocalDate fecha) {
        return intentar("revisar las fechas", () -> {
            List<Reserva> vencidas = sistema.comprobarFechas(fecha);
            if (vencidas.isEmpty()) {
                return "Revisión del " + fecha + " hecha: ninguna reserva venció.";
            }
            try {
                repositorio.marcarVencidas(vencidas);
            } catch (SQLException e) {
                return "Se revisaron las fechas, pero no se pudo guardar en la base de datos ("
                        + e.getMessage() + "). Reinicia el programa para recargar lo guardado.";
            }
            StringBuilder ids = new StringBuilder();
            for (Reserva r : vencidas) {
                ids.append(ids.length() == 0 ? "" : ", ").append(r.getId());
            }
            return "Revisión del " + fecha + " hecha: vencieron las reservas " + ids
                    + " y sus stands quedaron disponibles.";
        });
    }

    
    public String registrarPago(int idReserva, BigDecimal importe, LocalDate fecha) {
        return intentar("registrar el pago", () -> {
            Reserva reserva = sistema.buscarReserva(idReserva);
            sistema.registrarPago(idReserva, importe, fecha);
            List<Pago> pagos = reserva.getPagos();
            Pago nuevo = pagos.get(pagos.size() - 1);
            try {
                repositorio.insertarPago(reserva, nuevo);
            } catch (SQLException | RuntimeException e) {
                sistema.anularUltimoPago(idReserva);
                throw e;
            }
            return "Pago de $" + nuevo.getImporte() + " registrado. Stand " + reserva.getStand().getId()
                    + ": " + reserva.getStand().getEstado() + ", pendiente $" + reserva.getPendiente() + ".";
        });
    }

   
    public List<Pago> consultarPagos(int idReserva) {
        return sistema.consultarPagos(idReserva);
    }

    public List<Pago> consultarPagos(int idEditorial, int idReserva) {
        return sistema.consultarPagos(idEditorial, idReserva);
    }

    public List<PagoRegistrado> consultarPagos(YearMonth mes) {
        return sistema.consultarPagos(mes);
    }

    public String listarPagos(int idReserva) {
        return intentar("consultar los pagos", () -> {
            List<Pago> pagos = sistema.consultarPagos(idReserva);
            if (pagos.isEmpty()) {
                return "La reserva " + idReserva + " no tiene pagos.";
            }
            StringBuilder texto = new StringBuilder();
            int numero = 1;
            for (Pago p : pagos) {
                texto.append(String.format("  %d. %s  $%s%n", numero++, p.getFecha(), p.getImporte()));
            }
            return texto.toString().stripTrailing();
        });
    }

    public String corregirUltimoPago(int idReserva, BigDecimal nuevoImporte) {
        return intentar("corregir el pago", () -> {
            Reserva reserva = sistema.buscarReserva(idReserva);
            Pago anterior = sistema.corregirUltimoPago(idReserva, nuevoImporte);
            List<Pago> pagos = reserva.getPagos();
            Pago nuevo = pagos.get(pagos.size() - 1);
            try {
                repositorio.actualizarPago(reserva, anterior, nuevo);
            } catch (SQLException | RuntimeException e) {
                sistema.corregirUltimoPago(idReserva, anterior.getImporte());
                throw e;
            }
            return "Último pago corregido: de $" + anterior.getImporte() + " a $" + nuevo.getImporte() + ".";
        });
    }

    public String anularUltimoPago(int idReserva) {
        return intentar("anular el pago", () -> {
            Reserva reserva = sistema.buscarReserva(idReserva);
            Pago anulado = sistema.anularUltimoPago(idReserva);
            try {
                repositorio.eliminarPago(reserva, anulado);
            } catch (SQLException | RuntimeException e) {
                sistema.registrarPago(idReserva, anulado.getImporte(), anulado.getFecha());
                throw e;
            }
            return "Pago de $" + anulado.getImporte() + " (" + anulado.getFecha() + ") anulado. Stand "
                    + reserva.getStand().getId() + ": " + reserva.getStand().getEstado() + ".";
        });
    }

  

    private String describir(Stand s) {
        return "Stand " + s.getId() + ": " + s.getAncho() + " x " + s.getLargo() + " m ("
                + s.getSuperficie().setScale(2, java.math.RoundingMode.HALF_UP) + " m2), $"
                + s.getPrecioPorMetroCuadrado() + "/m2, total $" + s.getPrecioTotal()
                + ", " + s.getEstado();
    }

    private String describir(Reserva r) {
        return "Reserva " + r.getId() + ": " + r.getEditorial().getNombre() + ", stand "
                + r.getStand().getId() + " (" + r.getStand().getEstado() + "), creada "
                + r.getFechaCreacion() + ", vence " + r.getVencimiento() + ", liquidar antes de "
                + r.getLimiteLiquidacion() + ", total $" + r.getPrecioTotal() + ", abonado $"
                + r.getAbonado() + " (" + r.getPorcentajePagado() + "%), pendiente $" + r.getPendiente()
                + (r.isVencida() ? " [VENCIDA]" : "");
    }
}
