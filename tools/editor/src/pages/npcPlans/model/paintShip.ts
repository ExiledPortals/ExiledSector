import type { SampleContent } from '../../../shared/sampleContent/sampleContent.ts';
import { graphicsUrl, type BackgroundInstruction, type DrawInstruction, type EmptyMountInstruction, type SpriteInstruction } from './shipPicture.ts';

const EMPTY_SPACE_COLOUR = '#000000';
const MARKER_LINE_WIDTH = 1.5;
const HARDPOINT_MARKER_WIDTH_SHARE = 0.7;

export type LoadedImages = ReadonlyMap<string, HTMLImageElement | null>;

const imageRequests = new Map<string, Promise<HTMLImageElement | null>>();

export function loadGameImage(gamePath: string, content: SampleContent): Promise<HTMLImageElement | null> {
  const url = graphicsUrl(gamePath, content);
  let request = imageRequests.get(url);
  if (!request) {
    request = new Promise((resolve) => {
      const image = new Image();
      image.onload = () => resolve(image);
      image.onerror = () => resolve(null);
      image.src = url;
    });
    imageRequests.set(url, request);
  }
  return request;
}

export async function loadGameImages(gamePaths: readonly string[], content: SampleContent): Promise<LoadedImages> {
  const loaded = await Promise.all(gamePaths.map(async (gamePath) => [gamePath, await loadGameImage(gamePath, content)] as const));
  return new Map(loaded);
}

function paintBackground(context: CanvasRenderingContext2D, instruction: BackgroundInstruction, image: HTMLImageElement, boxSize: number, pixelRatio: number) {
  const side = Math.min(boxSize * pixelRatio, image.naturalWidth, image.naturalHeight);
  const sourceX = instruction.focusX * (image.naturalWidth - side);
  const sourceY = instruction.focusY * (image.naturalHeight - side);
  context.drawImage(image, sourceX, sourceY, side, side, 0, 0, boxSize, boxSize);
}

function paintSprite(context: CanvasRenderingContext2D, instruction: SpriteInstruction, image: HTMLImageElement) {
  const width = instruction.width ?? image.naturalWidth;
  const height = instruction.height ?? image.naturalHeight;
  context.save();
  context.globalCompositeOperation = instruction.additive ? 'lighter' : 'source-over';
  context.translate(instruction.x, instruction.y);
  context.rotate(instruction.rotation);
  context.scale(instruction.scale, instruction.scale);
  context.drawImage(image, -instruction.pivotX * width, -instruction.pivotY * height, width, height);
  context.restore();
}

function paintEmptyMount(context: CanvasRenderingContext2D, instruction: EmptyMountInstruction) {
  const radius = instruction.radius;
  context.save();
  context.translate(instruction.x, instruction.y);
  context.rotate(instruction.rotation);
  context.strokeStyle = instruction.colour;
  context.lineWidth = MARKER_LINE_WIDTH;
  context.beginPath();
  if (instruction.hardpoint) {
    context.rect(-radius * HARDPOINT_MARKER_WIDTH_SHARE, -radius, 2 * radius * HARDPOINT_MARKER_WIDTH_SHARE, 2 * radius);
  } else {
    context.arc(0, 0, radius, 0, 2 * Math.PI);
  }
  context.stroke();
  context.restore();
}

export function paintShip(context: CanvasRenderingContext2D, instructions: readonly DrawInstruction[], images: LoadedImages, boxSize: number, pixelRatio: number) {
  context.setTransform(pixelRatio, 0, 0, pixelRatio, 0, 0);
  context.fillStyle = EMPTY_SPACE_COLOUR;
  context.fillRect(0, 0, boxSize, boxSize);
  for (const instruction of instructions) {
    if (instruction.kind === 'emptyMount') {
      paintEmptyMount(context, instruction);
      continue;
    }
    const image = images.get(instruction.image);
    if (!image) {
      continue;
    }
    if (instruction.kind === 'background') {
      paintBackground(context, instruction, image, boxSize, pixelRatio);
    } else {
      paintSprite(context, instruction, image);
    }
  }
}
