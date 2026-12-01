package filey.modelo.persistencia;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import filey.modelo.datos.Editorial;
import filey.modelo.datos.Pago;
import filey.modelo.datos.Reserva;
import filey.modelo.datos.Stand;
import filey.modelo.excepciones.OperacionNoPermitidaException;
import filey.modelo.excepciones.RegistroDuplicadoException;
import filey.modelo.excepciones.RegistroNoEncontradoException;

public final class RepositorioFiley {

    
    public record StandGuardado(Stand stand, String estado) { }

   
    public record ReservaGuardada(int id, int idEditorial, int idStand, LocalDate fechaCreacion,
                                  LocalDate vencimiento, LocalDate limiteLiquidacion,
                                  boolean vencida, List<Pago> pagos) { }

    @FunctionalInterface
    private interface TrabajoSql {
        void ejecutar(Connection con) throws SQLException;
    }

   
    private void enTransaccion(TrabajoSql trabajo) throws SQLException {
        try (Connection con = ConexionBD.obtenerEscritura()) {
            con.setAutoCommit(false);
            try {
                trabajo.ejecutar(con);
                con.commit();
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

   
    public List<Editorial> cargarEditoriales() throws SQLException {
        String sql = "SELECT id, nombre FROM editorial ORDER BY id";
        List<Editorial> lista = new ArrayList<>();
        try (Connection con = ConexionBD.obtener();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(new Editorial(rs.getInt("id"), rs.getString("nombre")));
            }
        }
        return lista;
    }

    public void insertarEditorial(Editorial editorial) throws SQLException {
        try {
            enTransaccion(con -> {
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO editorial (id, nombre) VALUES (?, ?)")) {
                    ps.setInt(1, editorial.getId());
                    ps.setString(2, editorial.getNombre());
                    ps.executeUpdate();
                }
            });
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new RegistroDuplicadoException(
                    "La editorial " + editorial.getId() + " ya existe en la base de datos.");
        }
    }

    public void actualizarEditorial(Editorial editorial) throws SQLException {
        enTransaccion(con -> {
            try (PreparedStatement ps = con.prepareStatement("UPDATE editorial SET nombre = ? WHERE id = ?")) {
                ps.setString(1, editorial.getNombre());
                ps.setInt(2, editorial.getId());
                exigirFilas(ps.executeUpdate(), "La editorial " + editorial.getId());
            }
        });
    }

    public void eliminarEditorial(int id) throws SQLException {
        try {
            enTransaccion(con -> {
                try (PreparedStatement ps = con.prepareStatement("DELETE FROM editorial WHERE id = ?")) {
                    ps.setInt(1, id);
                    exigirFilas(ps.executeUpdate(), "La editorial " + id);
                }
            });
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new OperacionNoPermitidaException(
                    "No se puede eliminar la editorial " + id + ": tiene reservas asociadas.");
        }
    }


    public List<StandGuardado> cargarStands() throws SQLException {
        String sql = "SELECT id, ancho, largo, precio_m2, estado FROM stand ORDER BY id";
        List<StandGuardado> lista = new ArrayList<>();
        try (Connection con = ConexionBD.obtener();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Stand stand = new Stand(rs.getInt("id"), rs.getBigDecimal("ancho"),
                        rs.getBigDecimal("largo"), rs.getBigDecimal("precio_m2"));
                lista.add(new StandGuardado(stand, rs.getString("estado")));
            }
        }
        return lista;
    }

    public void insertarStand(Stand stand) throws SQLException {
        try {
            enTransaccion(con -> {
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO stand (id, ancho, largo, precio_m2, estado) VALUES (?, ?, ?, ?, ?)")) {
                    ps.setInt(1, stand.getId());
                    ps.setBigDecimal(2, stand.getAncho());
                    ps.setBigDecimal(3, stand.getLargo());
                    ps.setBigDecimal(4, stand.getPrecioPorMetroCuadrado());
                    ps.setString(5, stand.getEstado().name());
                    ps.executeUpdate();
                }
            });
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new RegistroDuplicadoException("El stand " + stand.getId() + " ya existe en la base de datos.");
        }
    }


    public void actualizarStand(Stand stand) throws SQLException {
        enTransaccion(con -> actualizarStand(con, stand));
    }

    public void eliminarStand(int id) throws SQLException {
        try {
            enTransaccion(con -> {
                try (PreparedStatement ps = con.prepareStatement("DELETE FROM stand WHERE id = ?")) {
                    ps.setInt(1, id);
                    exigirFilas(ps.executeUpdate(), "El stand " + id);
                }
            });
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new OperacionNoPermitidaException(
                    "No se puede eliminar el stand " + id + ": tiene reservas registradas.");
        }
    }

    private void actualizarStand(Connection con, Stand stand) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "UPDATE stand SET ancho = ?, largo = ?, precio_m2 = ?, estado = ? WHERE id = ?")) {
            ps.setBigDecimal(1, stand.getAncho());
            ps.setBigDecimal(2, stand.getLargo());
            ps.setBigDecimal(3, stand.getPrecioPorMetroCuadrado());
            ps.setString(4, stand.getEstado().name());
            ps.setInt(5, stand.getId());
            exigirFilas(ps.executeUpdate(), "El stand " + stand.getId());
        }
    }

  
    public List<ReservaGuardada> cargarReservas() throws SQLException {
        Map<Integer, List<Pago>> pagosPorReserva = new LinkedHashMap<>();
        List<ReservaGuardada> lista = new ArrayList<>();
        try (Connection con = ConexionBD.obtener()) {
            String columnaIdPago = columnaIdPago(con);
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT id_reserva, importe, fecha FROM pago ORDER BY id_reserva, fecha, " + columnaIdPago);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    pagosPorReserva.computeIfAbsent(rs.getInt("id_reserva"), k -> new ArrayList<>())
                            .add(new Pago(rs.getBigDecimal("importe"), rs.getObject("fecha", LocalDate.class)));
                }
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT id, id_editorial, id_stand, fecha_creacion, vencimiento, limite_liquidacion, vencida "
                            + "FROM reserva ORDER BY id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    lista.add(new ReservaGuardada(id, rs.getInt("id_editorial"), rs.getInt("id_stand"),
                            rs.getObject("fecha_creacion", LocalDate.class),
                            rs.getObject("vencimiento", LocalDate.class),
                            rs.getObject("limite_liquidacion", LocalDate.class),
                            rs.getBoolean("vencida"),
                            pagosPorReserva.getOrDefault(id, List.of())));
                }
            }
        }
        return lista;
    }


    private String columnaIdPago(Connection con) throws SQLException {
        try (ResultSet claves = con.getMetaData().getPrimaryKeys(con.getCatalog(), null, "pago")) {
            return claves.next() && "id".equalsIgnoreCase(claves.getString("COLUMN_NAME")) ? "id" : "id_pago";
        }
    }

    public void insertarReserva(Reserva reserva) throws SQLException {
        try {
            enTransaccion(con -> {
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO reserva (id, id_editorial, id_stand, fecha_creacion, vencimiento, "
                                + "limite_liquidacion, vencida) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
                    ps.setInt(1, reserva.getId());
                    ps.setInt(2, reserva.getEditorial().getId());
                    ps.setInt(3, reserva.getStand().getId());
                    ps.setObject(4, reserva.getFechaCreacion());
                    ps.setObject(5, reserva.getVencimiento());
                    ps.setObject(6, reserva.getLimiteLiquidacion());
                    ps.setBoolean(7, reserva.isVencida());
                    ps.executeUpdate();
                }
                actualizarStand(con, reserva.getStand());
            });
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new RegistroDuplicadoException(
                    "La reserva " + reserva.getId() + " ya existe en la base de datos.");
        }
    }

    public void actualizarVencimiento(Reserva reserva) throws SQLException {
        enTransaccion(con -> {
            try (PreparedStatement ps = con.prepareStatement("UPDATE reserva SET vencimiento = ? WHERE id = ?")) {
                ps.setObject(1, reserva.getVencimiento());
                ps.setInt(2, reserva.getId());
                exigirFilas(ps.executeUpdate(), "La reserva " + reserva.getId());
            }
        });
    }

    public void actualizarLimiteLiquidacion(Reserva reserva) throws SQLException {
        enTransaccion(con -> {
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE reserva SET limite_liquidacion = ? WHERE id = ?")) {
                ps.setObject(1, reserva.getLimiteLiquidacion());
                ps.setInt(2, reserva.getId());
                exigirFilas(ps.executeUpdate(), "La reserva " + reserva.getId());
            }
        });
    }

    public void eliminarReserva(Reserva reserva) throws SQLException {
        try {
            enTransaccion(con -> {
                try (PreparedStatement ps = con.prepareStatement("DELETE FROM reserva WHERE id = ?")) {
                    ps.setInt(1, reserva.getId());
                    exigirFilas(ps.executeUpdate(), "La reserva " + reserva.getId());
                }
                actualizarStand(con, reserva.getStand());
            });
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new OperacionNoPermitidaException(
                    "No se puede eliminar la reserva " + reserva.getId() + ": tiene pagos registrados.");
        }
    }

    
    public void marcarVencidas(List<Reserva> vencidas) throws SQLException {
        enTransaccion(con -> {
            for (Reserva reserva : vencidas) {
                try (PreparedStatement ps = con.prepareStatement("UPDATE reserva SET vencida = ? WHERE id = ?")) {
                    ps.setBoolean(1, reserva.isVencida());
                    ps.setInt(2, reserva.getId());
                    exigirFilas(ps.executeUpdate(), "La reserva " + reserva.getId());
                }
                actualizarStand(con, reserva.getStand());
            }
        });
    }

 
    public void insertarPago(Reserva reserva, Pago pago) throws SQLException {
        try {
            enTransaccion(con -> {
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO pago (id_reserva, importe, fecha) VALUES (?, ?, ?)")) {
                    ps.setInt(1, reserva.getId());
                    ps.setBigDecimal(2, pago.getImporte());
                    ps.setObject(3, pago.getFecha());
                    ps.executeUpdate();
                }
                actualizarStand(con, reserva.getStand());
            });
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new RegistroDuplicadoException("Ya existe un pago igual (misma reserva, fecha e importe).");
        }
    }

    public void actualizarPago(Reserva reserva, Pago anterior, Pago nuevo) throws SQLException {
        try {
            enTransaccion(con -> {
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE pago SET importe = ? WHERE id_reserva = ? AND fecha = ? AND importe = ?")) {
                    ps.setBigDecimal(1, nuevo.getImporte());
                    ps.setInt(2, reserva.getId());
                    ps.setObject(3, anterior.getFecha());
                    ps.setBigDecimal(4, anterior.getImporte());
                    exigirFilas(ps.executeUpdate(), "El pago");
                }
                actualizarStand(con, reserva.getStand());
            });
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new RegistroDuplicadoException("Ya existe un pago igual (misma reserva, fecha e importe).");
        }
    }

    public void eliminarPago(Reserva reserva, Pago pago) throws SQLException {
        enTransaccion(con -> {
            try (PreparedStatement ps = con.prepareStatement(
                    "DELETE FROM pago WHERE id_reserva = ? AND fecha = ? AND importe = ?")) {
                ps.setInt(1, reserva.getId());
                ps.setObject(2, pago.getFecha());
                ps.setBigDecimal(3, pago.getImporte());
                exigirFilas(ps.executeUpdate(), "El pago");
            }
            actualizarStand(con, reserva.getStand());
        });
    }

  

    private static void exigirFilas(int filas, String que) {
        if (filas == 0) {
            throw new RegistroNoEncontradoException(que + " no está en la base de datos.");
        }
    }
}
