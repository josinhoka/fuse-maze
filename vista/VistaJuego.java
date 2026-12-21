package vista;

import modelo.*;
import items.*;
//import items.Puerta;

import javax.swing.JPanel;
import java.awt.Graphics;
import java.awt.Color;

// Importamos las herramientas de eventos de teclado
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;

import java.awt.Font;
import java.awt.FontMetrics;

// librerias para imagenes
import java.awt.Image;
import javax.imageio.ImageIO;
import java.io.File;
import java.io.IOException;

import java.awt.image.BufferedImage;

import core.EstadoJuego;

public class VistaJuego extends JPanel implements KeyListener, Runnable {

    // Añadimos una variable para guardar nuestro motor
    private Thread hiloJuego;
    // El pintor necesita ver el mapa para saber qué dibujar
    private GestorTablero mapa;
    private Jugador jugador;
    // Nuestra escala: cada casilla ocupará 40x40 píxeles
    private final int TAMANO_CELDA = 40;

    // 1. Declaramos la variable para la imagen en RAM
    private Image spriteJugador;
    private Image spriteBomba;

    private Image spriteMuroDeAcero;
    private Image spriteMuroDestructible;

    private BufferedImage spriteSheetJugador;
    private BufferedImage spriteSheetMuerte;

    // --- Personaje del jugador ---
    // Para volver al personaje original: RUTA_SPRITES_JUGADOR = "recursos/spritesheet_fuse_maze.png"
    // y RUTA_SPRITES_MUERTE = null (vuelve a pintarse el bloque rojo al morir).
    private static final String RUTA_SPRITES_JUGADOR = "recursos/spritesheet_fuse_maze_minero.png";
    private static final String RUTA_SPRITES_MUERTE = "recursos/fuse_maze_minero_muerte.png";

    // --- Sprites del mundo ---
    // Si alguna ruta es null o el archivo no existe, se pintan los cuadrados de color de siempre.
    private static final String RUTA_SPRITES_FUEGO = "recursos/fuse_maze_fuego.png";     // 8 piezas x 3 fotogramas
    private static final String RUTA_SPRITES_ENEMIGO = "recursos/fuse_maze_enemigo.png"; // 4 fotogramas de aleteo
    private static final String RUTA_SPRITES_ITEMS = "recursos/fuse_maze_items.png";     // vida, fuego, bomba, puerta cerrada/abierta
    private static final String RUTA_SPRITES_BOMBA = "recursos/fuse_maze_bomba.png";     // 4 fotogramas (chispa y latido); null = bomba.png fija
    private BufferedImage spriteSheetBomba;
    private BufferedImage spriteSheetFuego;
    private BufferedImage spriteSheetEnemigo;
    private BufferedImage spriteSheetItems;

    // Columnas de la hoja de fuego
    private static final int FUEGO_CENTRO = 0, FUEGO_HORIZONTAL = 1, FUEGO_VERTICAL = 2,
            FUEGO_PUNTA_IZQ = 3, FUEGO_PUNTA_DER = 4, FUEGO_PUNTA_ARR = 5, FUEGO_PUNTA_ABJ = 6;

    // Ticks que dura la animación de muerte antes de revivir (60 ticks ~ 1 segundo)
    private static final int DURACION_MUERTE = 60;
    private int ticksMuerte = 0;

    // Variable que gobernará todo el motor
    private EstadoJuego estadoActual;
    private int nivelActual = 1; // Controla en qué stage estamos
    private final int MAX_NIVELES = 2;

    public VistaJuego(GestorTablero mapa, Jugador jugador) {
        this.mapa = mapa;
        this.jugador = jugador;

        // INICIALIZAMOS: El juego arranca en el menú principal
        this.estadoActual = EstadoJuego.MENU_PRINCIPAL;

        // 2. Cargamos el PNG desde el disco duro a la RAM
        try {
            this.spriteJugador = ImageIO.read(new File("recursos/jugador.png"));
        } catch (IOException e) {
            System.out.println("¡Error! No se ha encontrado la imagen jugador.png");
            e.printStackTrace();
        }
        /////////////////////////
        // 2.1 Cargamos el PNG desde el disco duro a la RAM --> Lo mismo pero con la
        ///////////////////////// bomba
        try {
            this.spriteBomba = ImageIO.read(new File("recursos/bomba.png"));
        } catch (IOException e) {
            System.out.println("¡Error! No se ha encontrado la imagen bomba.png");
            e.printStackTrace();
        }
        try {
            this.spriteMuroDeAcero = ImageIO.read(new File("recursos/MuroDeAcero.png"));
        } catch (IOException e) {
            System.out.println("¡Error! No se ha encontrado la imagen del Muro de Acero.png");
            e.printStackTrace();
        }
        try {
            this.spriteMuroDestructible = ImageIO.read(new File("recursos/MuroDestructible.png"));
        } catch (IOException e) {
            System.out.println("¡Error! No se ha encontrado la imagen del Muro Destructible.png");
            e.printStackTrace();
        }
        /////////////////////////

        this.setFocusable(true);
        this.addKeyListener(this);

        // TRAMPA CLÁSICA DE SWING:
        // Si no le decimos al panel que puede tener el "foco" del sistema operativo,
        // ignorará todas las teclas que pulsemos.
        this.setFocusable(true);

        // Nos suscribimos a nosotros mismos para escuchar los eventos de teclado
        this.addKeyListener(this);

        try {
            // Te pedirá que busques un spritesheet real en Google y lo guardes aquí
            this.spriteSheetJugador = ImageIO.read(new File(RUTA_SPRITES_JUGADOR));
        } catch (IOException e) {
        }
        ;
        try {
            if (RUTA_SPRITES_MUERTE != null) {
                this.spriteSheetMuerte = ImageIO.read(new File(RUTA_SPRITES_MUERTE));
            }
        } catch (IOException e) {
            // Si no existe, se usa el bloque rojo de siempre
        }
        this.spriteSheetFuego = cargarOpcional(RUTA_SPRITES_FUEGO);
        this.spriteSheetEnemigo = cargarOpcional(RUTA_SPRITES_ENEMIGO);
        this.spriteSheetItems = cargarOpcional(RUTA_SPRITES_ITEMS);
        this.spriteSheetBomba = cargarOpcional(RUTA_SPRITES_BOMBA);
    }

    /** Carga una imagen si la ruta existe; si no, devuelve null y se usará el color de respaldo. */
    private BufferedImage cargarOpcional(String ruta) {
        if (ruta == null) {
            return null;
        }
        try {
            return ImageIO.read(new File(ruta));
        } catch (IOException e) {
            return null;
        }
    }

    /** Dibuja la celda (columna, fila) de una hoja de sprites dividida en columnas x filas. */
    private void dibujarDeHoja(Graphics g, BufferedImage hoja, int columnas, int filas, int columna, int fila,
            int pixelX, int pixelY) {
        int ancho = hoja.getWidth() / columnas;
        int alto = hoja.getHeight() / filas;
        g.drawImage(hoja, pixelX, pixelY, pixelX + TAMANO_CELDA, pixelY + TAMANO_CELDA,
                columna * ancho, fila * alto, (columna + 1) * ancho, (fila + 1) * alto, null);
    }

    /** Elige la pieza de fuego mirando si las casillas vecinas también arden. */
    private int piezaDeFuego(int x, int y) {
        boolean izq = this.mapa.obtenerElementoEn(x - 1, y) instanceof Fuego;
        boolean der = this.mapa.obtenerElementoEn(x + 1, y) instanceof Fuego;
        boolean arr = this.mapa.obtenerElementoEn(x, y - 1) instanceof Fuego;
        boolean abj = this.mapa.obtenerElementoEn(x, y + 1) instanceof Fuego;
        boolean horizontal = izq || der;
        boolean vertical = arr || abj;

        if (horizontal && vertical) return FUEGO_CENTRO;
        if (izq && der) return FUEGO_HORIZONTAL;
        if (arr && abj) return FUEGO_VERTICAL;
        if (der) return FUEGO_PUNTA_IZQ; // solo arde a su derecha: es el extremo izquierdo
        if (izq) return FUEGO_PUNTA_DER;
        if (abj) return FUEGO_PUNTA_ARR;
        if (arr) return FUEGO_PUNTA_ABJ;
        return FUEGO_CENTRO; // explosión aislada (bomba rodeada de muros)

    }

    public void iniciarJuego() {
        // Fabricamos el hilo pasándole esta misma clase (this) como la tarea a ejecutar
        hiloJuego = new Thread(this);
        // ¡Encendemos el motor! Esto llama automáticamente al método run() en segundo
        // plano
        hiloJuego.start();
    }

    // Al implementar Runnable, Java nos obliga a escribir el método public void
    // run()
    @Override
    public void run() {
        // Bucle infinito: el corazón del juego
        while (true) {

            if (this.estadoActual == EstadoJuego.JUGANDO) {
                this.mapa.actualizarMapa();
                if (this.jugador != null) {
                    this.jugador.actualizarAnimacion();
                }

                // Comprobamos victoria
                if (this.mapa.isNivelSuperado()) {
                    if (this.jugador != null) {
                        this.jugador.sumarPuntos(1000);
                    }
                    // Aquí podrías sumar 1 a una variable nivelActual para que sea dinámico
                    System.out.println("Cargando la Stage 2...");
                    // this.mapa.cargarNivel(2);

                    this.mapa.setNivelSuperado(false); // Reseteamos la bandera
                    this.nivelActual++; // Sumamos 1 al nivel
                    if (this.nivelActual > MAX_NIVELES) {
                        this.estadoActual = EstadoJuego.VICTORIA; // Llegaste al final del juego
                    } else {
                        this.estadoActual = EstadoJuego.TRANSICION_NIVEL; // Frenamos el juego
                    }
                }
                // Si acaba de morir, dejamos correr la animación de muerte antes de revivir
                else if (!this.jugador.isVivo() && this.spriteSheetMuerte != null
                        && this.mapa.getTicksPartida() > 0 && this.ticksMuerte < DURACION_MUERTE) {
                    this.ticksMuerte++;
                }
                // Comprobamos si el motor del mapa se ha quedado sin tiempo o si el jugador ha
                // muerto
                else if (this.mapa.getTicksPartida() <= 0 || !this.jugador.isVivo()) {
                    this.ticksMuerte = 0;

                    // BIFURCACIÓN: ¿Es un Game Over definitivo o le quedan intentos?
                    if (this.jugador.getVidas() < 0 || this.mapa.getTicksPartida() <= 0) {
                        System.out.println("Fin de partida definitivo. Vidas: " + this.jugador.getVidas());
                        this.estadoActual = EstadoJuego.GAME_OVER;
                    } else {
                        System.out.println(
                                "Jugador abatido. Vidas restantes: " + this.jugador.getVidas() + ". Reviviendo...");

                        // Revivimos al jugador en la casilla inicial
                        this.jugador.revivir(1, 1);

                        // Continuamos jugando
                        this.estadoActual = EstadoJuego.JUGANDO;
                    }
                }

            }

            // Si estamos en MENU o GAME_OVER, el mapa simplemente se queda congelado

            // RENDER: Dibujamos en pantalla SIEMPRE (menú, juego o fin)

            // 1. UPDATE (Actualizar la lógica matemática)
            // Le decimos al mapa que envejezca a las bombas

            // 2. RENDER (Dibujar en pantalla)
            // Forzamos a que se llame a paintComponent()
            repaint();

            // 3. SLEEP (Descansar)
            // Si no dormimos al hilo, consumirá el 100% de tu CPU y el juego irá a
            // velocidad hiperespacio.
            try {
                // Dormimos el hilo unos 16 milisegundos para lograr los ~60 FPS
                Thread.sleep(16);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    }

    ////////////////////////////////////////// --- MÉTODOS OBLIGATORIOS DEL
    ////////////////////////////////////////// KEYLISTENER ---

    @Override
    public void keyTyped(KeyEvent e) {
        // Lo dejamos vacío, no lo usamos
    }

    @Override
    public void keyReleased(KeyEvent e) {
        if (estadoActual == EstadoJuego.JUGANDO && jugador != null && jugador.isVivo()) {
            jugador.limpiarBuffer(e.getKeyCode());
        }
    }

    @Override
    public void keyPressed(KeyEvent e) {

        // --- 1. Controles si estamos en el Menú ---
        if (estadoActual == EstadoJuego.MENU_PRINCIPAL) {
            if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                this.mapa.cargarNivel(1);
                System.out.println("Cambiando a estado: JUGANDO");
                estadoActual = EstadoJuego.JUGANDO;
                // (Aquí cargaremos el Nivel 1 más adelante)
            }
            return; // Bloqueamos el resto del teclado (mover, bombas)
        }

        // --- NUEVO: Controles en la Pantalla de Stage ---
        if (estadoActual == EstadoJuego.TRANSICION_NIVEL) {
            if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                // El jugador ha respirado, cargamos el TXT correspondiente
                this.mapa.cargarNivel(this.nivelActual);
                this.estadoActual = EstadoJuego.JUGANDO;
            }
            return;
        }

        // --- 2. Controles si estamos en Game Over ---
        if (estadoActual == EstadoJuego.GAME_OVER) {
            if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                System.out.println("Reiniciando y volviendo al MENU");

                // ¡IMPORTANTE! Antes de volver al menú, tenemos que RESETEAR la partida actual
                if (this.jugador != null) {
                    this.jugador.resetearEstadisticasTotales();
                }
                this.nivelActual = 1;
                this.mapa.resetearTablero(); // (Ahora creamos este método en GestorTablero)
                estadoActual = EstadoJuego.MENU_PRINCIPAL;
            }
            return; // Bloqueamos el resto del teclado
        }

        // --- Controles si hemos GANADO el juego ---
        if (estadoActual == EstadoJuego.VICTORIA) {
            if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                System.out.println("Reiniciando desde la victoria al MENU");
                if (this.jugador != null) {
                    this.jugador.resetearEstadisticasTotales();
                }
                this.nivelActual = 1;
                this.mapa.resetearTablero();
                this.estadoActual = EstadoJuego.MENU_PRINCIPAL;
            }
            return;
        }

        // Todo el evento de la tecla que has pulsado viaja dentro del objeto 'e'
        int codigoTecla = e.getKeyCode();

        // --- 3. Controles normales (Solo si estamos JUGANDO) ---
        if (estadoActual == EstadoJuego.JUGANDO && jugador.isVivo()) {

            switch (codigoTecla) {
                case KeyEvent.VK_UP:
                    jugador.registrarInput(codigoTecla, 0, -1);
                    break;
                case KeyEvent.VK_DOWN:
                    jugador.registrarInput(codigoTecla, 0, 1);
                    break;
                case KeyEvent.VK_RIGHT:
                    jugador.registrarInput(codigoTecla, 1, 0);
                    break;
                case KeyEvent.VK_LEFT:
                    jugador.registrarInput(codigoTecla, -1, 0);
                    break;
                case KeyEvent.VK_SPACE:
                    jugador.ponerBomba();
                    break;
            }

            repaint();
        }
    }

    /////////////////////////////////////////////////////////////// FIN KEYLISTENER
    /////////////////////////////////////////////////////////////// //

    // Esta es la función nativa de Java que se encarga de dibujar.
    // El objeto "Graphics g" es nuestro pincel.
    @Override
    protected void paintComponent(Graphics g) {
        // Limpiamos el panel en cada fotograma para no dejar rastro
        super.paintComponent(g);

        switch (estadoActual) {
            case MENU_PRINCIPAL:
                // Pantalla negra con texto
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, getWidth(), getHeight());

                g.setColor(Color.WHITE);
                g.setFont(new Font("Arial", Font.BOLD, 30));

                // Texto centrado horizontalmente midiendo su ancho real
                String titulo = "FUSE MAZE";
                g.drawString(titulo, (getWidth() - g.getFontMetrics().stringWidth(titulo)) / 2, 200);
                g.setFont(new Font("Arial", Font.PLAIN, 18));
                String aviso = "Pulsa ENTER para empezar";
                g.drawString(aviso, (getWidth() - g.getFontMetrics().stringWidth(aviso)) / 2, 300);
                break;

            case JUGANDO:
                // Reloj común para las animaciones (fuego, murciélagos) y estado de la puerta
                long tiempoAnimacion = System.currentTimeMillis();
                boolean quedanEnemigos = this.mapa.quedanEnemigos();

                // 1. PINTAR EL ESCENARIO (El mapa y las bombas con sistema de CAPAS)
                for (int x = 0; x < this.mapa.getAncho(); x++) {
                    for (int y = 0; y < this.mapa.getAlto(); y++) {
                        ElementoTablero elemento = this.mapa.obtenerElementoEn(x, y);

                        if (elemento != null) {
                            // Multiplicamos la coordenada lógica por el tamaño en píxeles
                            int pixelX = x * TAMANO_CELDA;
                            int pixelY = y * TAMANO_CELDA;

                            if (elemento instanceof MuroDestructible) {
                                if (this.spriteMuroDestructible != null) {
                                    g.drawImage(this.spriteMuroDestructible, pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA,
                                            null);
                                } else {
                                    g.setColor(Color.ORANGE);
                                    g.fillRect(pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA);
                                }
                            } else if (elemento instanceof MuroFijo) {
                                if (this.spriteMuroDeAcero != null) {
                                    g.drawImage(this.spriteMuroDeAcero, pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA,
                                            null);
                                } else {
                                    g.setColor(Color.GRAY);
                                    g.fillRect(pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA);
                                }
                            } else if (elemento instanceof Bomba) {
                                if (this.spriteSheetBomba != null) {
                                    // Chispa y latido en 4 fotogramas (~120 ms cada uno)
                                    int fotograma = (int) ((tiempoAnimacion / 120) % 4);
                                    dibujarDeHoja(g, this.spriteSheetBomba, 4, 1, fotograma, 0, pixelX, pixelY);
                                } else if (this.spriteBomba != null) {
                                    g.drawImage(this.spriteBomba, pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA, null);
                                } else {
                                    g.setColor(Color.BLACK);
                                    g.fillRect(pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA);
                                }
                            } else if (elemento instanceof Fuego) {
                                if (this.spriteSheetFuego != null) {
                                    // La llama parpadea entre 3 fotogramas (~70 ms cada uno)
                                    int fotograma = (int) ((tiempoAnimacion / 70) % 3);
                                    dibujarDeHoja(g, this.spriteSheetFuego, 8, 3, piezaDeFuego(x, y), fotograma,
                                            pixelX, pixelY);
                                } else {
                                    g.setColor(Color.YELLOW);
                                    g.fillRect(pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA);
                                }
                            } else if (elemento instanceof PowerUpFuego) {
                                if (this.spriteSheetItems != null) {
                                    dibujarDeHoja(g, this.spriteSheetItems, 5, 1, 1, 0, pixelX, pixelY);
                                } else {
                                    g.setColor(Color.ORANGE);
                                    g.fillRect(pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA);
                                }
                            } else if (elemento instanceof PowerUpVida) {
                                if (this.spriteSheetItems != null) {
                                    dibujarDeHoja(g, this.spriteSheetItems, 5, 1, 0, 0, pixelX, pixelY);
                                } else {
                                    g.setColor(Color.MAGENTA);
                                    g.fillRect(pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA);
                                }
                            } else if (elemento instanceof Enemigo) {
                                if (this.spriteSheetEnemigo != null) {
                                    // Aleteo de 4 fotogramas; cada murciélago desfasado según su casilla
                                    int fotograma = (int) ((tiempoAnimacion / 110 + x + y) % 4);
                                    dibujarDeHoja(g, this.spriteSheetEnemigo, 4, 1, fotograma, 0, pixelX, pixelY);
                                } else {
                                    g.setColor(Color.RED);
                                    g.fillRect(pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA);
                                }
                            } else if (elemento instanceof Puerta) {
                                if (this.spriteSheetItems != null) {
                                    // Tapiada mientras queden enemigos; abierta cuando se puede pasar
                                    dibujarDeHoja(g, this.spriteSheetItems, 5, 1, quedanEnemigos ? 3 : 4, 0,
                                            pixelX, pixelY);
                                } else {
                                    g.setColor(Color.CYAN);
                                    g.fillRect(pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA);
                                }
                            } else if (elemento instanceof PowerUpBomba) {
                                if (this.spriteSheetItems != null) {
                                    dibujarDeHoja(g, this.spriteSheetItems, 5, 1, 2, 0, pixelX, pixelY);
                                } else {
                                    g.setColor(Color.GREEN);
                                    g.fillRect(pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA);
                                }
                            }
                        }
                    }
                }

                // 2. PINTAR A LOS ACTORES (Encima de todo lo demás)
                // Usamos el objeto jugador que recibimos en el constructor de la vista
                if (this.jugador != null) {
                    int pixelX = this.jugador.getPixelX();
                    int pixelY = this.jugador.getPixelY();

                    if (this.jugador.isVivo() && this.jugador.isVisible() && this.spriteSheetJugador != null) {

                        // Pedimos el estado actual a la base de datos del jugador
                        int fila = this.jugador.getDireccionMirada();
                        int columna = this.jugador.getFotogramaPaso();

                        // 1. Preguntamos a la imagen cuánto mide en total
                        int anchoTotal = this.spriteSheetJugador.getWidth();
                        int altoTotal = this.spriteSheetJugador.getHeight();

                        // 2. Calculamos el tamaño de la celda (5 columnas, 4 filas)
                        int anchoFotograma = anchoTotal / 5;
                        int altoFotograma = altoTotal / 4;

                        // 3. RECORTAMOS LA IMAGEN EN RAM
                        BufferedImage recorteActual = this.spriteSheetJugador.getSubimage(
                                columna * anchoFotograma,
                                fila * altoFotograma,
                                anchoFotograma,
                                altoFotograma);

                        // Dibujamos el recorte escalándolo al tamaño de nuestra celda (40x40)
                        g.drawImage(recorteActual, pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA, null);

                    } else if (!this.jugador.isVivo() && this.spriteSheetMuerte != null) {
                        // Animación de muerte: 5 fotogramas repartidos a lo largo de DURACION_MUERTE
                        int anchoFotograma = this.spriteSheetMuerte.getWidth() / 5;
                        int fotograma = Math.min(4, this.ticksMuerte * 5 / DURACION_MUERTE);
                        BufferedImage recorte = this.spriteSheetMuerte.getSubimage(
                                fotograma * anchoFotograma, 0, anchoFotograma, this.spriteSheetMuerte.getHeight());
                        g.drawImage(recorte, pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA, null);

                    } else if (!this.jugador.isVivo()) {
                        // Si está muerto, mantenemos tu bloque rojo oscuro dramático
                        g.setColor(Color.RED);
                        g.fillRect(pixelX, pixelY, TAMANO_CELDA, TAMANO_CELDA);
                    }
                }

                /////////////////// 3. PINTAR EL HUD ///////////////////////////
                // Elegimos un color que resalte sobre el gris del muro superior
                g.setColor(Color.WHITE);
                // Creamos una fuente tipo Arial, en negrita, tamaño 18
                g.setFont(new Font("Arial", Font.BOLD, 18));

                // Construimos los textos del HUD en orden de izquierda a derecha
                java.util.List<String> textosHud = new java.util.ArrayList<>();
                if (this.jugador != null) {
                    textosHud.add("Vidas: " + this.jugador.getVidas());
                    textosHud.add("Bombas: " + this.jugador.getMaxBombas());
                    textosHud.add("Puntos: " + String.format("%05d", this.jugador.getPuntuacion()));
                }
                textosHud.add("Stage: " + this.nivelActual);
                textosHud.add("Tiempo: " + this.mapa.getTiempoRestante());

                // Medimos el ancho real de cada texto y repartimos el hueco sobrante
                // a partes iguales, para que nada se salga del borde de la ventana
                FontMetrics fm = g.getFontMetrics();
                int margenHud = 14;
                int anchoTextos = 0;
                for (String texto : textosHud) {
                    anchoTextos += fm.stringWidth(texto);
                }
                int huecos = Math.max(1, textosHud.size() - 1);
                int separacion = Math.max(8, (getWidth() - 2 * margenHud - anchoTextos) / huecos);

                // Caja de fondo uniforme para que el texto no se mezcle con los muros
                int baseTexto = 27;
                int cajaX = 4;
                int cajaY = baseTexto - fm.getAscent() - 5;
                int cajaAncho = getWidth() - 2 * cajaX;
                int cajaAlto = fm.getAscent() + fm.getDescent() + 10;
                g.setColor(new Color(15, 15, 30, 215));
                g.fillRoundRect(cajaX, cajaY, cajaAncho, cajaAlto, 12, 12);
                g.setColor(new Color(255, 255, 255, 90));
                g.drawRoundRect(cajaX, cajaY, cajaAncho - 1, cajaAlto - 1, 12, 12);

                g.setColor(Color.WHITE);
                int xHud = margenHud;
                for (String texto : textosHud) {
                    g.drawString(texto, xHud, baseTexto);
                    xHud += fm.stringWidth(texto) + separacion;
                }
                break;
            ///////////////////////////////////////////////////////////////////

            case TRANSICION_NIVEL:
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, getWidth(), getHeight());

                g.setColor(Color.WHITE);
                g.setFont(new Font("Arial", Font.BOLD, 40));
                // Usamos la variable dinámica para escribir "STAGE 2", "STAGE 3", etc.
                g.drawString("STAGE " + this.nivelActual, 150, 250);

                g.setFont(new Font("Arial", Font.PLAIN, 18));
                g.drawString("Pulsa ENTER para empezar", 130, 350);
                break;

            case GAME_OVER:
                // Pantalla negra con texto rojo
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, getWidth(), getHeight());

                g.setColor(Color.RED);
                g.setFont(new Font("Arial", Font.BOLD, 40));
                g.drawString("HAS PERDIDO", 120, 250);

                g.setColor(Color.WHITE);
                g.setFont(new Font("Arial", Font.PLAIN, 18));
                g.drawString("Pulsa ENTER para volver al menú", 140, 350);
                break;

            case VICTORIA:
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, getWidth(), getHeight());

                g.setColor(Color.YELLOW); // Un color dorado para el triunfo
                g.setFont(new Font("Arial", Font.BOLD, 40));
                g.drawString("¡MISIÓN CUMPLIDA!", 100, 250);

                g.setColor(Color.WHITE);
                g.setFont(new Font("Arial", Font.PLAIN, 18));
                g.drawString("Has superado todos los niveles", 160, 300);
                g.drawString("Pulsa ENTER para volver al menú", 150, 350);
                break;

            default:
                break;

        }

    }

}
