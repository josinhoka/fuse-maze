package items;

import modelo.Jugador;

public class PowerUpBomba extends PowerUp {

    public PowerUpBomba(int x, int y) {
        super(x, y);
    }

    @Override
    public void aplicarEfecto(Jugador j) {
        j.incrementarMaxBombas();
        System.out.println("¡PowerUp recogido! Límite de bombas incrementado a: " + j.getMaxBombas());
    }
}
