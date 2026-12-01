# Sistema de Gestión de Stands - FILEY UADY (PD6)

Sistema integral desarrollado en Java bajo el patrón de arquitectura **Modelo-Vista-Controlador (MVC)** con persistencia de datos en **MySQL**. La aplicación permite administrar el ciclo completo (CRUD) de stands, editoriales y reservaciones para FILEY, incorporando en esta versión un módulo dedicado al control y seguimiento de pagos parciales.

se incluyen tambien los diagramas de entidad-relacion, conexiones DB y diagrama de clases del sistema, todas elaboradas con la herramienta de MERMAID
---

## Novedades de la Versión: Listado de pagos pendientes y completados

### explicacion del proceso

Se añadió Estado de pagos, un panel basado en PanelBase con dos pestañas cada pestaña muestra una tabla de solo lectura con una fila por editorial


Al iniciar la aplicación, ControladorFiley.cargarDesdeBaseDeDatos() carga las editoriales y los stands 

luego RepositorioFiley.cargarReservas() lee las reservas y sus pagos de MySQL y los vincula mediante id_reserva. 


SistemaFiley.cargarReserva(...) reconstruye cada reserva con su editorial, su stand y sus pagos, y la guarda en el mapa reservas.

Al abrir Estado de pagos, el panel llama a controlador.consultarReservas() para obtener las reservas en memoria, ñas agrupa por ID de editorial, suma sus precios y saldos, calcula el importe abonado y cuenta las reservas liquidadas y vencidas. 


Si todas las reservas de una editorial tienen saldo cero, la fila va a Pagos completos, Si alguna tiene saldo, va a Pagos pendientes. Ambos listados se recalculan al volver al panel.

---

## Enlace al video de explicacion

* [Ver demostración del sistema en YouTube](AQUI_VA_TU_ENLACE_DE_YOUTUBE)

---

## Acceso Directo al Código Fuente

* **Explorar todo el paquete fuente:** [`STANDS/STANDS/src/main/java/filey/`](STANDS/STANDS/src/main/java/filey/)
* **Clase Principal:** [`Main.java`](STANDS/STANDS/src/main/java/filey/Main.java)
* **Controlador:** [`controlador/ControladorFiley.java`](STANDS/STANDS/src/main/java/filey/controlador/ControladorFiley.java)
* **Modelo:** [`modelo/`](STANDS/STANDS/src/main/java/filey/modelo/)
  * [`modelo/datos/`](STANDS/STANDS/src/main/java/filey/modelo/datos/)
  * [`modelo/negocio/`](STANDS/STANDS/src/main/java/filey/modelo/negocio/)
  * [`modelo/persistencia/`](STANDS/STANDS/src/main/java/filey/modelo/persistencia/)
  * [`modelo/excepciones/`](STANDS/STANDS/src/main/java/filey/modelo/excepciones/)
  * [`modelo/notificaciones/`](STANDS/STANDS/src/main/java/filey/modelo/notificaciones/)
* **Vista:** [`vista/`](STANDS/STANDS/src/main/java/filey/vista/)
  * [`VentanaFiley.java`](STANDS/STANDS/src/main/java/filey/vista/VentanaFiley.java)
  * [`PanelPagos.java`](STANDS/STANDS/src/main/java/filey/vista/PanelPagos.java)
  * [`PanelReservas.java`](STANDS/STANDS/src/main/java/filey/vista/PanelReservas.java)
  * [`PanelEditoriales.java`](STANDS/STANDS/src/main/java/filey/vista/PanelEditoriales.java)
  * [`PanelStands.java`](STANDS/STANDS/src/main/java/filey/vista/PanelStands.java)
  * [`PanelBase.java`](STANDS/STANDS/src/main/java/filey/vista/PanelBase.java)
  * [`Entradas.java`](STANDS/STANDS/src/main/java/filey/vista/Entradas.java)

---

## Diagramas de Arquitectura y Base de Datos

Para visualizar los diagramas con mayor resolución y detalle, se incluyen los archivos originales en formato PDF en la raíz del repositorio:

### 1. Diagrama de Clases UML
* [Abrir Diagrama de Clases en PDF](diagrama%20clases.pdf)

![Diagrama de Clases UML](diagrama%20clases.png)

---

### 2. Diagrama Entidad-Relación (Base de Datos MySQL)
* [Abrir Diagrama Entidad-Relación en PDF](diagrama%20relacion-entidades.pdf)

![Diagrama Entidad-Relación](diagrama%20relacion-entidades.png)

---

### 3. Diagrama de Conexiones a la Base de Datos
* [Abrir Diagrama de Conexiones DB en PDF](diagrama%20conexiones%20db.pdf)

![Diagrama de Conexiones DB](diagrama-conexiones%20db.png)
