const paths = {
  back: "M14.5 5.5L8 12l6.5 6.5",
  captions: "M4 5.5h16v13H4zM7.5 14.5h4M14 14.5h2.5M7.5 11h2M12 11h4.5",
  captionsOff: "M4 5.5h16v13H4zM7.5 14.5h4M14 14.5h2.5M3 3l18 18",
  folder: "M3.5 18.5v-13h6l2 2.5h9v10.5z",
  forward: "M9.5 5.5L16 12l-6.5 6.5",
  fullscreen: "M4 9V4h5M15 4h5v5M20 15v5h-5M9 20H4v-5",
  fullscreenExit: "M9 4v5H4M20 9h-5V4M15 20v-5h5M4 15h5v5",
  list: "M4 6.5h16M4 12h16M4 17.5h10",
  muted: "M4 9.5v5h3.5L12 18.5v-13L7.5 9.5zM16 9.5l5 5M21 9.5l-5 5",
  next: "M6 5.5v13l9-6.5zM18.5 5.5v13",
  pause: "M8.5 5.5v13M15.5 5.5v13",
  play: "M8 5v14l11-7z",
  previous: "M18 5.5v13L9 12zM5.5 5.5v13",
  volume: "M4 9.5v5h3.5L12 18.5v-13L7.5 9.5zM15.5 9a4.5 4.5 0 0 1 0 6M18 6.5a8 8 0 0 1 0 11",
};

export function icon(name: keyof typeof paths): Element {
  const holder = document.createElement("template");
  holder.innerHTML = svg(name);
  return holder.content.children[0] as Element;
}

export function setIcon(button: HTMLElement, name: keyof typeof paths): void {
  button.innerHTML = svg(name);
}

function svg(name: keyof typeof paths): string {
  return `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${paths[name]}"/></svg>`;
}
