package filey.modelo.negocio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import filey.modelo.datos.Configuracion;
import filey.modelo.datos.Editorial;
import filey.modelo.datos.EstadoStand;
import filey.modelo.datos.Pago;
import filey.modelo.datos.Reserva;
import filey.modelo.datos.Stand;
import filey.modelo.excepciones.DatosInvalidosException;
import filey.modelo.excepciones.OperacionNoPermitidaException;
import filey.modelo.excepciones.RegistroDuplicadoException;
import filey.modelo.excepciones.RegistroNoEncontradoException;
import filey.modelo.notificaciones.Sujeto;

public final class SistemaFiley {
    public record PagoRegistrado(Reserva reserva, Pago pago) { }

    private final Configuracion configuracion;
    private final Sujeto notificador;
    private final Map<Integer, Stand> stands = new LinkedHashMap<>();
    private final Map<Integer, Editorial> editoriales = new LinkedHashMap<>();
    private final Map<Integer, Reserva> reservas = new LinkedHashMap<>();
    private final Set<String> avisosEmitidos = new HashSet<>();
    private int siguienteReserva = 1;

    public SistemaFiley(Configuracion configuracion, Sujeto notificador) {
        this.configuracion = Objects.requireNonNull(configuracion);
        this.notificador = Objects.requireNonNull(notificador);
    }

    public Configuracion getConfiguracion() { return configuracion; }



    public void registrarEditorial(Editorial editorial) {
        Objects.requireNonNull(editorial);
        if (editoriales.containsKey(editorial.getId())) {
            throw new RegistroDuplicadoException("Ya existe una editorial con el ID " + editorial.getId() + ".");
        }
        if (nombreEnUso(editorial.getNombre(), editorial.getId())) {
            throw new RegistroDuplicadoException("Ya existe una editorial llamada \"" + editorial.getNombre() + "\".");
        }
        editoriales.put(editorial.getId(), editorial);
        notificador.suscribir(editorial.getId(), editorial);
    }

    public Editorial buscarEditorial(int id) {
        Editorial editorial = editoriales.get(id);
        if (editorial == null) {
            throw new RegistroNoEncontradoException("No existe una editorial con el ID " + id + ".");
        }
        return editorial;
    }

    public List<Editorial> consultarEditoriales() { return List.copyOf(editoriales.values()); }

    public void editarEditorial(int id, String nuevoNombre) {
        Editorial editorial = buscarEditorial(id);
        if (nuevoNombre == null || nuevoNombre.isBlank()) {
            throw new DatosInvalidosException("El nombre de la editorial no puede estar vacío.");
        }
        if (nombreEnUso(nuevoNombre.strip(), id)) {
            throw new RegistroDuplicadoException("Ya existe otra editorial llamada \"" + nuevoNombre.strip() + "\".");
        }
        editorial.renombrar(nuevoNombre);
    }

    public void eliminarEditorial(int id) {
        Editorial editorial = buscarEditorial(id);
        if (reservas.values().stream().anyMatch(r -> r.getEditorial().getId() == id)) {
            throw new OperacionNoPermitidaException(
                    "No se puede eliminar la editorial " + id + ": tiene reservas asociadas.");
        }
        editoriales.remove(id);
        notificador.retirar(id, editorial);
    }

    private boolean nombreEnUso(String nombre, int idExcluido) {
        return editoriales.values().stream()
                .anyMatch(e -> e.getId() != idExcluido && e.getNombre().equalsIgnoreCase(nombre.strip()));
    }

    // =============== CRUD de stands ===============

    public void registrarStand(Stand stand) {
        Objects.requireNonNull(stand);
        if (stand.getEstado() != EstadoStand.DISPONIBLE) {
            throw new OperacionNoPermitidaException("El stand debe registrarse disponible.");
        }
        if (stands.containsKey(stand.getId())) {
            throw new RegistroDuplicadoException("Ya existe un stand con el ID " + stand.getId() + ".");
        }
        stands.put(stand.getId(), stand);
    }

    public Stand buscarStand(int id) {
        Stand stand = stands.get(id);
        if (stand == null) {
            throw new RegistroNoEncontradoException("No existe un stand con el ID " + id + ".");
        }
        return stand;
    }

    public List<Stand> consultarStands() { return List.copyOf(stands.values()); }

    public List<Stand> consultarDisponibles() {
        return stands.values().stream().filter(s -> s.getEstado() == EstadoStand.DISPONIBLE).toList();
    }

    
    public void editarStand(int id, BigDecimal ancho, BigDecimal largo, BigDecimal precioPorMetro) {
        Stand stand = buscarStand(id);
        if (tieneReservas(id)) {
            throw new OperacionNoPermitidaException(
                    "No se puede editar el stand " + id + ": ya tiene reservas registradas.");
        }
        stand.editarMedidas(ancho, largo, precioPorMetro);
    }

    public void eliminarStand(int id) {
        buscarStand(id);
        if (tieneReservas(id)) {
            throw new OperacionNoPermitidaException(
                    "No se puede eliminar el stand " + id + ": tiene reservas registradas.");
        }
        stands.remove(id);
    }

    public void bloquearStand(int idStand) { buscarStand(idStand).bloquear(); }
    public void desbloquearStand(int idStand) { buscarStand(idStand).desbloquear(); }

    private boolean tieneReservas(int idStand) {
        return reservas.values().stream().anyMatch(r -> r.getStand().getId() == idStand);
    }

   

    public Reserva crearReserva(int idEditorial, int idStand, LocalDate fecha) {
        Objects.requireNonNull(fecha);
        Editorial editorial = buscarEditorial(idEditorial);
        Stand stand = buscarStand(idStand);
        if (fecha.isAfter(configuracion.getLimiteReserva())) {
            throw new OperacionNoPermitidaException("Se ha superado la fecha límite de reserva ("
                    + configuracion.getLimiteReserva() + ").");
        }
        LocalDate vencimiento = fecha.plusDays(configuracion.getDiasParaPagarReserva());
        if (vencimiento.isAfter(configuracion.getLimiteReserva())) {
            vencimiento = configuracion.getLimiteReserva();
        }
        Reserva reserva = stand.reservar(siguienteReserva, editorial, fecha, vencimiento,
                configuracion.getLimiteLiquidacion());
        reservas.put(siguienteReserva++, reserva);
        return reserva;
    }

   
    public Reserva cargarReserva(int id, int idEditorial, int idStand, LocalDate fechaCreacion,
                                 LocalDate vencimiento, LocalDate limiteLiquidacion,
                                 boolean vencida, List<Pago> pagos) {
        if (reservas.containsKey(id)) {
            throw new RegistroDuplicadoException("Ya existe una reserva con el ID " + id + ".");
        }
        Reserva reserva = buscarStand(idStand).reservar(id, buscarEditorial(idEditorial),
                fechaCreacion, vencimiento, limiteLiquidacion);
        for (Pago pago : pagos) {
            reserva.registrarPago(pago.getImporte(), pago.getFecha());
        }
        if (vencida) {
            reserva.vencerSiCorresponde(vencimiento.plusDays(1));
        }
        reservas.put(id, reserva);
        siguienteReserva = Math.max(siguienteReserva, id + 1);
        return reserva;
    }

    public Reserva buscarReserva(int id) {
        Reserva reserva = reservas.get(id);
        if (reserva == null) {
            throw new RegistroNoEncontradoException("No existe una reserva con el ID " + id + ".");
        }
        return reserva;
    }

    public List<Reserva> consultarReservas() { return List.copyOf(reservas.values()); }

    public void cambiarVencimiento(int idReserva, LocalDate nuevoVencimiento) {
        buscarReserva(idReserva).cambiarVencimiento(nuevoVencimiento);
    }

    public void cambiarLimiteLiquidacion(int idReserva, LocalDate nuevoLimite) {
        buscarReserva(idReserva).cambiarLimiteLiquidacion(nuevoLimite);
    }

   
    public void cancelarReserva(int idReserva) {
        Reserva reserva = buscarReserva(idReserva);
        reserva.cancelar();
        reservas.remove(idReserva);
    }


    public void registrarPago(int idReserva, BigDecimal importe, LocalDate fecha) {
        buscarReserva(idReserva).registrarPago(importe, fecha);
    }

    public List<Pago> consultarPagos(int idReserva) {
        return buscarReserva(idReserva).getPagos();
    }

    public List<Pago> consultarPagos(int idEditorial, int idReserva) {
        buscarEditorial(idEditorial);
        Reserva reserva = buscarReserva(idReserva);
        if (reserva.getEditorial().getId() != idEditorial) {
            throw new RegistroNoEncontradoException("La reserva " + idReserva
                    + " no pertenece a la editorial " + idEditorial + ".");
        }
        return reserva.getPagos();
    }

    public List<PagoRegistrado> consultarPagos(YearMonth mes) {
        Objects.requireNonNull(mes, "El mes es obligatorio.");
        return reservas.values().stream()
                .flatMap(reserva -> reserva.getPagos().stream()
                        .filter(pago -> YearMonth.from(pago.getFecha()).equals(mes))
                        .map(pago -> new PagoRegistrado(reserva, pago)))
                .sorted(java.util.Comparator
                        .comparing((PagoRegistrado registro) -> registro.pago().getFecha())
                        .thenComparingInt(registro -> registro.reserva().getId()))
                .toList();
    }

    public Pago corregirUltimoPago(int idReserva, BigDecimal nuevoImporte) {
        return buscarReserva(idReserva).corregirUltimoPago(nuevoImporte);
    }

    public Pago anularUltimoPago(int idReserva) {
        return buscarReserva(idReserva).anularUltimoPago();
    }

   
    public List<Reserva> comprobarFechas(LocalDate fecha) {
        Objects.requireNonNull(fecha);
        List<Reserva> nuevasVencidas = new ArrayList<>();
        for (Reserva reserva : reservas.values()) {
            if (fecha.isBefore(reserva.getFechaCreacion())) { continue; }
            if (reserva.vencerSiCorresponde(fecha)) { nuevasVencidas.add(reserva); }
            if (reserva.isVencida() || reserva.getPendiente().signum() == 0) { continue; }
            if (!reserva.alcanzaMinimo()) {
                avisar(reserva, "RESERVA", reserva.getVencimiento(), fecha,
                        "Vence el plazo para cubrir al menos el 15% de la reserva");
            }
            avisar(reserva, "DESCUENTO", configuracion.getLimiteDescuento(), fecha,
                    "Vence el plazo de descuento por pronto pago");
            avisar(reserva, "LIQUIDACION", reserva.getLimiteLiquidacion(), fecha,
                    "Vence el plazo para liquidar el saldo");
        }
        return nuevasVencidas;
    }

    private void avisar(Reserva reserva, String tipo, LocalDate limite, LocalDate fecha, String texto) {
        if (fecha.isBefore(limite.minusDays(configuracion.getDiasAnticipacionAviso()))
                || fecha.isAfter(limite)) { return; }
        String clave = reserva.getId() + ":" + tipo + ":" + limite;
        if (!avisosEmitidos.contains(clave)) {
            notificador.notificar(reserva.getEditorial().getId(), texto + " el " + limite
                    + " (reserva " + reserva.getId() + ", stand " + reserva.getStand().getId() + ").");
            avisosEmitidos.add(clave);
        }
    }
}
