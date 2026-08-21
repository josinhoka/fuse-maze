package modelo;

import items.*; // Necesita importar items para poder usar los PowerUps al pisarlos

public class Jugador extends ElementoTablero {

    // private int maxBombas;
    private int radioFuego;
    private boolean vivo;
    private int vidas;
    // Problema del cooldown. Jugador a veces se mueve dos veces seguidas.
    private long ultimoMovimiento; // Guardamos la marca de tiempo

    // 0: Abajo, 1: Arriba, 2: Izquierda, 3: Derecha (Dependerá del orden de tu
    // imagen)
    private int direccionMirada;
    // 0, 1, 2, 3, 4 (Para ir ciclando entre los fotogramas del paso)
    private int fotogramaPaso;

    // Variables para la animación fluida
    private int pixelX;
    private int pixelY;
    private boolean enTransito;
    private int tickAnimacion;
    private final int TAMANO_CELDA = 40;

    // Variables para el efecto de Spawn (parpadeo)
    private boolean parpadeando;
    private int ticksParpadeo;
    private boolean visible = true;

    // Buffer de input para evitar el "Grid-Locking"
    private Integer bufferDirX = null;
    private Integer bufferDirY = null;
    private Integer bufferCodigoTecla = null;

    // ¡La clave! El jugador guarda un puntero/teléfono directo al mapa
    private GestorTablero mapa;

    public Jugador(int x, int y, GestorTablero mapa) {
        super(x, y, true); // El jugador es sólido para los enemigos
        this.mapa = mapa;
        // this.maxBombas = 1;
        this.radioFuego = 1;
        this.vivo = true;
        this.vidas = 3;
        this.ultimoMovimiento = 0;
        this.direccionMirada = 0;
        this.fotogramaPaso = 0;

        // Inicializar posición visual
        this.pixelX = x * TAMANO_CELDA;
        this.pixelY = y * TAMANO_CELDA;
        this.enTransito = false;
        this.tickAnimacion = 0;
    }

    // Getters para que la Vista pueda leer el estado
    public int getDireccionMirada() {
        return direccionMirada;
    }

    public int getFotogramaPaso() {
        return fotogramaPaso;
    }

    public int getPixelX() {
        return pixelX;
    }

    public int getPixelY() {
        return pixelY;
    }

    public boolean isVisible() {
        return visible;
    }

    public void sincronizarPosicionVisual(int xLogica, int yLogica) {
        this.x = xLogica;
        this.y = yLogica;
        this.pixelX = xLogica * TAMANO_CELDA;
        this.pixelY = yLogica * TAMANO_CELDA;
        this.enTransito = false; // Detener cualquier movimiento antiguo
        this.fotogramaPaso = 0;

        // Iniciar el efecto de parpadeo de spawn
        this.parpadeando = true;
        this.ticksParpadeo = 0;
        this.visible = true;
    }

    public void registrarInput(int codigoTecla, int direccionX, int direccionY) {
        if (!vivo)
            return;

        if (enTransito) {
            // Guardamos en el buffer para ejecutarlo al llegar
            this.bufferDirX = direccionX;
            this.bufferDirY = direccionY;
            this.bufferCodigoTecla = codigoTecla;
        } else {
            intentarMover(direccionX, direccionY);
        }
    }

    public void limpiarBuffer(int codigoTecla) {
        if (this.bufferCodigoTecla != null && this.bufferCodigoTecla == codigoTecla) {
            this.bufferDirX = null;
            this.bufferDirY = null;
            this.bufferCodigoTecla = null;
        }
    }

    public void intentarMover(int direccionX, int direccionY) {
        if (!vivo)
            return;

        // --- RATE LIMITING: Bloqueamos el spam del teclado ---
        long ahora = System.currentTimeMillis();
        if (ahora - this.ultimoMovimiento < 40) {
            // Si han pasado menos de 150ms desde el último paso, ignoramos la tecla
            return;
        }
        // -----------------------------------------------------

        // Mirar al futuro
        int nuevaX = this.x + direccionX;
        int nuevaY = this.y + direccionY;

        // Pedir permiso al mapa
        ElementoTablero obstaculo = mapa.obtenerElementoEn(nuevaX, nuevaY);

        if (obstaculo instanceof Enemigo) {
            this.jugadorMuere();
            return;
        }

        if (obstaculo instanceof Puerta) {
            if (!this.mapa.quedanEnemigos()) {
                System.out.println("¡Nivel despejado! Abriendo puerta...");
                this.mapa.setNivelSuperado(true);
            } else {
                System.out.println("La puerta está cerrada. Aún quedan enemigos.");
            }
        }

        // Si no hay obstáculo (null) o el obstáculo no es sólido (ej. se puede pisar)
        if (obstaculo == null || !obstaculo.esSolido()) {
            this.x = nuevaX;
            this.y = nuevaY;
            this.enTransito = true; // Empieza la transición visual

            // Actualizamos la marca de tiempo solo si el movimiento ha sido exitoso
            this.ultimoMovimiento = ahora;

            // 1. ACTUALIZAR DIRECCIÓN (Incluso si chocamos con la pared, queremos que gire
            // la cabeza,
            // pero lo dejamos aquí para que coincida con el movimiento exitoso. Si quieres
            // que gire al chocar
            // podrías moverlo fuera del if)
            if (direccionX == 1)
                this.direccionMirada = 3; // Derecha
            else if (direccionX == -1)
                this.direccionMirada = 2; // Izquierda
            else if (direccionY == 1)
                this.direccionMirada = 0; // Abajo
            else if (direccionY == -1)
                this.direccionMirada = 1; // Arriba

            // 2. ACTUALIZAR POSICIÓN LÓGICA (Ya se hizo arriba)

            if (obstaculo instanceof PowerUp) {
                // tratar el elmento dependiendo del tipo en el jugador
                // Lo "desenmascaramos" (Casting)
                PowerUp premio = (PowerUp) obstaculo;

                premio.aplicarEfecto(this);

                // Lo borrramos de la cuadríacula
                this.mapa.eliminarElemento(nuevaX, nuevaY);
                // Disparamos el efecto de sonido
                utils.GestorAudio.reproducirSFX("recursos/sonidos/powerup.wav");
            }

        }
    }

    public void actualizarAnimacion() {
        if (!vivo)
            return;

        // --- Lógica del Parpadeo de Spawn ---
        if (parpadeando) {
            ticksParpadeo++;
            if (ticksParpadeo % 10 == 0) {
                visible = !visible; // Alternar visibilidad cada 10 ticks
            }
            if (ticksParpadeo >= 60) {
                parpadeando = false;
                visible = true; // Asegurar que termina visible
            }
        }
        // ------------------------------------

        int destinoX = this.x * TAMANO_CELDA;
        int destinoY = this.y * TAMANO_CELDA;

        if (enTransito) {
            // Deslizamiento suave (2 píxeles por tick)
            int velocidadPixel = 2;

            if (this.pixelX < destinoX)
                this.pixelX += velocidadPixel;
            if (this.pixelX > destinoX)
                this.pixelX -= velocidadPixel;
            if (this.pixelY < destinoY)
                this.pixelY += velocidadPixel;
            if (this.pixelY > destinoY)
                this.pixelY -= velocidadPixel;

            // Animación temporalizada
            tickAnimacion++;
            if (tickAnimacion >= 5) { // Cambiar de frame cada 5 ticks
                this.fotogramaPaso = (this.fotogramaPaso + 1) % 5;
                tickAnimacion = 0;
            }

            // Comprobar si hemos llegado al destino
            if (this.pixelX == destinoX && this.pixelY == destinoY) {
                this.enTransito = false;
                this.fotogramaPaso = 0; // Volver al frame de reposo si queremos

                // --- EVALUAR BUFFER DE INPUT ---
                if (this.bufferDirX != null && this.bufferDirY != null) {
                    int bX = this.bufferDirX;
                    int bY = this.bufferDirY;
                    this.bufferDirX = null;
                    this.bufferDirY = null;
                    this.bufferCodigoTecla = null;
                    // Intentamos movernos inmediatamente usando la tecla guardada
                    this.intentarMover(bX, bY);
                }
            }
        }
    }

    /*
     * public void ponerBomba() {
     * // 1. Fabricamos una bomba nueva.
     * // Le pasamos nuestra posición actual (this.x, this.y) para que nazca debajo
     * de
     * // nosotros.
     * // Le pasamos nuestro radio y nuestra referencia al mapa.
     * if (!vivo)
     * return;
     * 
     * Bomba nuevaBomba = new Bomba(this.x, this.y, this.radioFuego, this.mapa);
     * // 2. Le decimos al mapa que la guarde en la matriz.
     * this.mapa.agregarElemento(nuevaBomba);
     * }
     */
    public void ponerBomba() {
        if (!vivo)
            return;

        // 1. Calculamos dónde está el centro visual del personaje AHORA mismo
        // Sumamos 20 píxeles para apuntar al centro de su dibujo (asumiendo celdas de
        // 40x40)
        int centroVisualX = this.pixelX + 20;
        int centroVisualY = this.pixelY + 20;

        // 2. Traducimos ese centro de píxeles a la cuadrícula lógica de la matriz
        int casillaBombaX = centroVisualX / 40;
        int casillaBombaY = centroVisualY / 40;

        // 3. Fabricamos la bomba en la casilla que realmente está pisando
        Bomba nuevaBomba = new Bomba(casillaBombaX, casillaBombaY, this.radioFuego, this.mapa);

        // 4. Le decimos al mapa que la guarde
        this.mapa.agregarElemento(nuevaBomba);
    }

    public void resetearestadisticas() {
        this.radioFuego = 1;
        // this.velocidad = 1;
        // this.maxBombas = 1;
    }

    public void jugadorMuere() {
        if (!vivo)
            return;

        this.vivo = false;
        this.vidas--;
        System.out.println("¡::CALAVERA::! Vidas Restantes: " + this.vidas);
    }

    public boolean isVivo() {
        return this.vivo;
    }

    public int getVidas() {
        return this.vidas;
    }

    public int getRadioFuego() {
        return this.radioFuego;
    }

    public void setRadioFuego(int a) {
        this.radioFuego = a;
    }

    public void setVivo(boolean vivo) {
        this.vivo = vivo;
    }

    public void setVidas(int vidas) {
        this.vidas = vidas;
    }

}