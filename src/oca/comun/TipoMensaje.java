package oca.comun;

import java.io.Serializable;

public enum TipoMensaje implements Serializable {
    LOGIN,              
    BIENVENIDA,         
    ESTADO_PARTIDA,     
    TU_TURNO,           
    TIRAR_DADO,         
    RESULTADO_TIRADA,   
    ERROR,              
    FIN_PARTIDA,        
    DESCONEXION         
}