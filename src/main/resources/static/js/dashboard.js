/* ===== Dashboard de CarpiFinanzas (modo demo y panel privado) =====
 * 1) Pide el resumen a la API (demo: /api/demo/resumen, panel: /api/panel/resumen).
 * 2) Dibuja las tarjetas, los dos gráficos y la lista de movimientos.
 * 3) Permite filtrar haciendo clic en una categoría o en una barra de día.
 */
'use strict';

// ---------- Configuración ----------
const URL_API = document.body.dataset.api || '/api/demo/resumen';
const ES_PRIVADO = document.body.dataset.privado === 'true';
const MOVIMIENTOS_SIN_FILTRO = 8;
const COLORES_CATEGORIAS = [
  '#1f3a66', '#e8a933', '#2bb57f', '#4f7fd1', '#c0562b',
  '#7a5cc2', '#17a2b8', '#d1477a', '#8a96a8', '#9bbf3b'
];
const COLOR_BARRAS = '#1f3a66';
const COLOR_BARRA_SELECCIONADA = '#e8a933';

const formatoSoles = new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' });

// Los gráficos toman sus colores de texto de las variables del CSS (así respetan el modo oscuro)
const estilos = getComputedStyle(document.documentElement);
Chart.defaults.color = estilos.getPropertyValue('--texto-suave').trim();
Chart.defaults.borderColor = estilos.getPropertyValue('--borde').trim();
const COLOR_FONDO_PANEL = estilos.getPropertyValue('--panel').trim();

// ---------- Estado de la pantalla ----------
let periodoActual = 'mes';
let resumen = null;          // última respuesta de la API
let filtroCategoria = null;  // categoría seleccionada (o null)
let filtroFecha = null;      // día seleccionado, formato "2026-12-11" (o null)
let graficoCategorias = null;
let graficoDias = null;

// ---------- Utilidades ----------

/** Convierte "2026-12-11" en una fecha local (evita el desfase de zona horaria). */
function convertirFecha(texto) {
  const [anio, mes, dia] = texto.split('-').map(Number);
  return new Date(anio, mes - 1, dia);
}

function fechaCorta(texto) {
  return convertirFecha(texto).toLocaleDateString('es-PE', { day: 'numeric', month: 'short' });
}

/** Crea un elemento HTML. Usa textContent, así el texto nunca se interpreta como HTML. */
function crearElemento(etiqueta, clase, texto) {
  const elemento = document.createElement(etiqueta);
  if (clase) elemento.className = clase;
  if (texto !== undefined) elemento.textContent = texto;
  return elemento;
}

function obtener(id) {
  return document.getElementById(id);
}

function mostrarEstado(mensaje) {
  obtener('estado').textContent = mensaje;
}

// ---------- Carga de datos ----------

/** En el panel privado, el token llega en el enlace (?t=...). Lo guardamos y lo quitamos de la barra de direcciones. */
function obtenerToken() {
  const enEnlace = new URLSearchParams(location.search).get('t');
  if (enEnlace) {
    sessionStorage.setItem('carpiToken', enEnlace);
    history.replaceState(null, '', location.pathname);
  }
  return sessionStorage.getItem('carpiToken');
}

async function cargarResumen() {
  mostrarEstado('Cargando datos…');
  // El plan gratuito de Render duerme el servidor: la primera visita puede tardar
  const avisoLento = setTimeout(() => {
    mostrarEstado('Despertando el servidor… el plan gratuito puede tardar hasta un minuto la primera vez ⏳');
  }, 4000);

  try {
    const opciones = {};
    if (ES_PRIVADO) {
      const token = obtenerToken();
      if (!token) {
        mostrarEstado('Para ver tu panel, escríbele /panel al bot de Telegram 🦫');
        return;
      }
      opciones.headers = { Authorization: 'Bearer ' + token };
    }

    const respuesta = await fetch(`${URL_API}?periodo=${periodoActual}`, opciones);
    if (respuesta.status === 401) {
      sessionStorage.removeItem('carpiToken');
      mostrarEstado('Tu enlace venció o no es válido. Escríbele /panel al bot para recibir uno nuevo 🦫');
      return;
    }
    if (!respuesta.ok) throw new Error('Respuesta HTTP ' + respuesta.status);
    resumen = await respuesta.json();
    filtroCategoria = null;
    filtroFecha = null;
    mostrarEstado('');
    dibujarTodo(true);
  } catch (error) {
    console.error(error);
    mostrarEstado('No se pudieron cargar los datos. Recarga la página para intentarlo de nuevo.');
  } finally {
    clearTimeout(avisoLento);
  }
}

// ---------- Dibujo ----------

/** @param animar true cuando cambian los datos (se anima); false al filtrar (sin parpadeo) */
function dibujarTodo(animar) {
  dibujarTarjetas();
  dibujarLeyenda();
  dibujarGraficoCategorias(animar);
  dibujarGraficoDias(animar);
  dibujarMovimientos();
}

function dibujarTarjetas() {
  const ingresos = resumen.ingresosPeriodo;
  const gastos = resumen.gastosPeriodo;

  obtener('valorSaldo').textContent = formatoSoles.format(resumen.saldoActual);
  obtener('valorIngresos').textContent = formatoSoles.format(ingresos);
  obtener('valorGastos').textContent = formatoSoles.format(gastos);

  obtener('detallePeriodo').textContent = resumen.periodo === 'todo'
    ? 'Todo el historial'
    : `Del ${fechaCorta(resumen.desde)} al ${fechaCorta(resumen.hasta)}`;
  obtener('detalleBalance').textContent = `Balance del periodo: ${formatoSoles.format(ingresos - gastos)}`;

  obtener('valorHormiga').textContent = formatoSoles.format(resumen.gastosHormiga);
  const porcentaje = gastos > 0 ? Math.round((resumen.gastosHormiga / gastos) * 100) : 0;
  obtener('detalleHormiga').textContent =
    `${resumen.cantidadGastosHormiga} gastos de hasta S/ 10 · ${porcentaje}% de tus gastos`;
}

function colorDeCategoria(indice) {
  return COLORES_CATEGORIAS[indice % COLORES_CATEGORIAS.length];
}

/** Lista de categorías al lado de la dona; cada una es un botón que filtra. */
function dibujarLeyenda() {
  const lista = obtener('leyendaCategorias');
  lista.replaceChildren();

  const categorias = resumen.gastosPorCategoria;
  if (categorias.length === 0) {
    lista.appendChild(crearElemento('li', 'vacio', 'Sin gastos en este periodo.'));
    return;
  }

  const totalGastos = categorias.reduce((suma, c) => suma + c.total, 0);
  categorias.forEach((categoria, indice) => {
    const boton = crearElemento('button');
    boton.type = 'button';
    if (categoria.categoria === filtroCategoria) boton.classList.add('seleccionada');

    const punto = crearElemento('span', 'punto');
    punto.style.background = colorDeCategoria(indice);
    const porcentaje = Math.round((categoria.total / totalGastos) * 100);

    boton.append(
      punto,
      crearElemento('span', 'nombre', categoria.categoria),
      crearElemento('span', 'monto', `${formatoSoles.format(categoria.total)} · ${porcentaje}%`)
    );
    boton.addEventListener('click', () => alternarFiltroCategoria(categoria.categoria));

    const elemento = crearElemento('li');
    elemento.appendChild(boton);
    lista.appendChild(elemento);
  });
}

function dibujarGraficoCategorias(animar) {
  if (graficoCategorias) graficoCategorias.destroy();
  const categorias = resumen.gastosPorCategoria;

  // Si hay una categoría elegida, las demás se ven apagadas
  const colores = categorias.map((categoria, indice) => {
    const color = colorDeCategoria(indice);
    return (!filtroCategoria || filtroCategoria === categoria.categoria) ? color : color + '40';
  });

  graficoCategorias = new Chart(obtener('graficoCategorias'), {
    type: 'doughnut',
    data: {
      labels: categorias.map(c => c.categoria),
      datasets: [{
        data: categorias.map(c => c.total),
        backgroundColor: colores,
        borderColor: COLOR_FONDO_PANEL,
        borderWidth: 2
      }]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      cutout: '62%',
      animation: animar ? { duration: 600 } : false,
      plugins: {
        legend: { display: false },
        tooltip: { callbacks: { label: (contexto) => ` ${contexto.label}: ${formatoSoles.format(contexto.parsed)}` } }
      },
      onClick: (evento, elementos) => {
        if (elementos.length > 0) alternarFiltroCategoria(categorias[elementos[0].index].categoria);
      },
      onHover: (evento, elementos) => {
        evento.native.target.style.cursor = elementos.length > 0 ? 'pointer' : 'default';
      }
    }
  });
}

function dibujarGraficoDias(animar) {
  if (graficoDias) graficoDias.destroy();
  const dias = resumen.gastosPorDia;

  // El día elegido se pinta de otro color; los demás se apagan
  const colores = dias.map(dia => {
    if (!filtroFecha) return COLOR_BARRAS;
    return dia.fecha === filtroFecha ? COLOR_BARRA_SELECCIONADA : COLOR_BARRAS + '40';
  });

  graficoDias = new Chart(obtener('graficoDias'), {
    type: 'bar',
    data: {
      labels: dias.map(d => fechaCorta(d.fecha)),
      datasets: [{ data: dias.map(d => d.total), backgroundColor: colores, borderRadius: 4 }]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      animation: animar ? { duration: 600 } : false,
      plugins: {
        legend: { display: false },
        tooltip: { callbacks: { label: (contexto) => ` ${formatoSoles.format(contexto.parsed.y)}` } }
      },
      scales: {
        x: { grid: { display: false }, ticks: { maxRotation: 0, autoSkip: true, maxTicksLimit: 10 } },
        y: { beginAtZero: true, ticks: { callback: (valor) => 'S/ ' + valor } }
      },
      onClick: (evento, elementos) => {
        if (elementos.length > 0) alternarFiltroFecha(dias[elementos[0].index].fecha);
      },
      onHover: (evento, elementos) => {
        evento.native.target.style.cursor = elementos.length > 0 ? 'pointer' : 'default';
      }
    }
  });
}

function dibujarMovimientos() {
  const lista = obtener('listaMovimientos');
  lista.replaceChildren();

  const hayFiltro = filtroCategoria !== null || filtroFecha !== null;
  let movimientos = resumen.ultimosMovimientos.filter(m =>
    (filtroCategoria === null || m.categoria === filtroCategoria) &&
    (filtroFecha === null || m.fecha === filtroFecha));
  // Sin filtro mostramos solo los más recientes; con filtro, todos los que coinciden
  if (!hayFiltro) movimientos = movimientos.slice(0, MOVIMIENTOS_SIN_FILTRO);

  // Título e indicador del filtro activo
  const partes = [];
  if (filtroCategoria !== null) partes.push(filtroCategoria);
  if (filtroFecha !== null) partes.push(fechaCorta(filtroFecha));
  obtener('tituloMovimientos').textContent = hayFiltro
    ? `Movimientos · ${partes.join(' · ')}`
    : 'Últimos movimientos';
  obtener('botonQuitarFiltro').hidden = !hayFiltro;

  if (movimientos.length === 0) {
    lista.appendChild(crearElemento('li', 'vacio', 'No hay movimientos con ese filtro.'));
    return;
  }

  movimientos.forEach(movimiento => {
    const esIngreso = movimiento.tipo === 'INGRESO';
    const tipo = esIngreso ? 'ingreso' : 'gasto';

    const detalle = crearElemento('small', null,
      `${fechaCorta(movimiento.fecha)}${movimiento.categoria ? ' · ' + movimiento.categoria : ''}`);
    const texto = crearElemento('div', 'movimiento-texto');
    texto.append(crearElemento('strong', null, movimiento.descripcion || '(sin descripción)'), detalle);

    const monto = crearElemento('span', `movimiento-monto ${tipo}`,
      `${esIngreso ? '+' : '−'}${formatoSoles.format(movimiento.monto)}`);

    const elemento = crearElemento('li', 'movimiento');
    elemento.append(crearElemento('span', `movimiento-icono ${tipo}`, esIngreso ? '⬆️' : '⬇️'), texto, monto);
    lista.appendChild(elemento);
  });
}

// ---------- Filtros ----------

function alternarFiltroCategoria(categoria) {
  filtroCategoria = (filtroCategoria === categoria) ? null : categoria;
  dibujarTodo(false);
}

function alternarFiltroFecha(fecha) {
  filtroFecha = (filtroFecha === fecha) ? null : fecha;
  dibujarTodo(false);
}

function quitarFiltros() {
  filtroCategoria = null;
  filtroFecha = null;
  dibujarTodo(false);
}

// ---------- Eventos ----------

document.querySelectorAll('.periodo').forEach(boton => {
  boton.addEventListener('click', () => {
    periodoActual = boton.dataset.periodo;
    document.querySelectorAll('.periodo').forEach(otro => {
      const activo = otro === boton;
      otro.classList.toggle('activo', activo);
      otro.setAttribute('aria-pressed', String(activo));
    });
    cargarResumen();
  });
});

obtener('botonQuitarFiltro').addEventListener('click', quitarFiltros);

// Botón "Ocultar montos" (solo existe en el panel privado)
const botonOcultar = obtener('botonOcultar');
if (botonOcultar) {
  botonOcultar.addEventListener('click', () => {
    const oculto = document.body.classList.toggle('ocultar-montos');
    botonOcultar.textContent = oculto ? '👁 Mostrar montos' : '🙈 Ocultar montos';
    botonOcultar.setAttribute('aria-pressed', String(oculto));
  });
}

// ---------- Actualización en vivo (solo panel privado) ----------
// Cada pocos segundos se consulta la API en silencio; si hay datos nuevos, se redibuja todo.
// Así, cuando registras un gasto en Telegram, el panel se actualiza solo.
const INTERVALO_REFRESCO_MS = 4000;

async function refrescarEnSegundoPlano() {
  if (!ES_PRIVADO || document.hidden || !resumen) return;
  const token = sessionStorage.getItem('carpiToken');
  if (!token) return;
  try {
    const respuesta = await fetch(`${URL_API}?periodo=${periodoActual}`, {
      headers: { Authorization: 'Bearer ' + token }
    });
    if (!respuesta.ok) return;
    const nuevo = await respuesta.json();
    if (JSON.stringify(nuevo) === JSON.stringify(resumen)) return; // sin cambios
    resumen = nuevo;
    dibujarTodo(true); // los filtros elegidos se mantienen
  } catch (error) {
    // Sin conexión un momento: se reintenta en el siguiente ciclo
  }
}

if (ES_PRIVADO) setInterval(refrescarEnSegundoPlano, INTERVALO_REFRESCO_MS);

// Arranque
cargarResumen();