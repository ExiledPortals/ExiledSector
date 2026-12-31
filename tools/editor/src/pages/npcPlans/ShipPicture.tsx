import { Box, Group, Modal, Skeleton, Stack, Text, Tooltip, UnstyledButton } from '@mantine/core';
import { useEffect, useMemo, useRef, useState } from 'react';
import { loadGameImages, paintShip } from './model/paintShip.ts';
import type { SampleContent } from '../../shared/sampleContent/sampleContent.ts';
import { graphicsUrl, instructionImages, shipDrawInstructions, type DrawInstruction, type PictureWing, type ShipPicture as ShipPictureData } from './model/shipPicture.ts';

const THUMBNAIL_SIZE = 168;
const ENLARGED_SIZE = 640;
const WING_ICON_SIZE = 28;
const ENLARGED_WING_ICON_SIZE = 48;
const WING_ICON_BACKGROUND = '#05070d';

interface ShipCanvasProps {
  picture: ShipPictureData;
  content: SampleContent;
  seedText: string;
  boxSize: number;
  label: string;
}

function ShipCanvas({ picture, content, seedText, boxSize, label }: ShipCanvasProps) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const instructions = useMemo(() => shipDrawInstructions(picture, boxSize, seedText), [picture, boxSize, seedText]);
  const [paintedInstructions, setPaintedInstructions] = useState<DrawInstruction[] | null>(null);
  const pixelRatio = typeof window === 'undefined' ? 1 : window.devicePixelRatio || 1;
  useEffect(() => {
    let current = true;
    void loadGameImages(instructionImages(instructions), content).then((images) => {
      const context = canvasRef.current?.getContext('2d');
      if (!current) {
        return;
      }
      if (context) {
        paintShip(context, instructions, images, boxSize, pixelRatio);
      }
      setPaintedInstructions(instructions);
    });
    return () => {
      current = false;
    };
  }, [instructions, content, boxSize, pixelRatio]);
  const painted = paintedInstructions === instructions;
  return (
    <Box pos="relative" w={boxSize} h={boxSize}>
      <canvas ref={canvasRef} width={boxSize * pixelRatio} height={boxSize * pixelRatio} style={{ width: boxSize, height: boxSize, display: 'block' }} aria-label={label} />
      {painted ? null : <Skeleton pos="absolute" top={0} left={0} w={boxSize} h={boxSize} radius={0} aria-label={`Loading ${label}`} />}
    </Box>
  );
}

interface WingIconsProps {
  wings: PictureWing[];
  content: SampleContent;
  wingNames: Record<string, string>;
  iconSize: number;
}

function WingIcons({ wings, content, wingNames, iconSize }: WingIconsProps) {
  const counted = new Map<string, { wing: PictureWing; count: number }>();
  for (const wing of wings) {
    const entry = counted.get(wing.id);
    if (entry) {
      entry.count += 1;
    } else {
      counted.set(wing.id, { wing, count: 1 });
    }
  }
  return (
    <Stack gap={4}>
      {[...counted.values()].map(({ wing, count }) => (
        <Tooltip key={wing.id} label={wingNames[wing.id] ?? wing.id} withArrow>
          <Group gap={2} wrap="nowrap">
            <img
              src={graphicsUrl(wing.sprite, content)}
              alt={wingNames[wing.id] ?? wing.id}
              width={iconSize}
              height={iconSize}
              style={{ objectFit: 'contain', background: WING_ICON_BACKGROUND }}
            />
            {count > 1 ? (
              <Text size="xs" c="dimmed">
                ×{count}
              </Text>
            ) : null}
          </Group>
        </Tooltip>
      ))}
    </Stack>
  );
}

interface ShipPictureProps {
  picture: ShipPictureData;
  content: SampleContent;
  shipName: string;
  hullName: string;
  wingNames: Record<string, string>;
}

export function ShipPicture({ picture, content, shipName, hullName, wingNames }: ShipPictureProps) {
  const [enlarged, setEnlarged] = useState(false);
  const label = `Picture of ${shipName}`;
  return (
    <Group gap={4} align="flex-start" wrap="nowrap">
      <UnstyledButton onClick={() => setEnlarged(true)} aria-label={`Enlarge picture of ${shipName}`}>
        <ShipCanvas picture={picture} content={content} seedText={shipName} boxSize={THUMBNAIL_SIZE} label={label} />
      </UnstyledButton>
      {picture.wings.length > 0 ? <WingIcons wings={picture.wings} content={content} wingNames={wingNames} iconSize={WING_ICON_SIZE} /> : null}
      <Modal opened={enlarged} onClose={() => setEnlarged(false)} title={hullName} size="auto" centered>
        <Group gap="xs" align="flex-start" wrap="nowrap">
          <ShipCanvas picture={picture} content={content} seedText={shipName} boxSize={ENLARGED_SIZE} label={`Enlarged picture of ${shipName}`} />
          {picture.wings.length > 0 ? <WingIcons wings={picture.wings} content={content} wingNames={wingNames} iconSize={ENLARGED_WING_ICON_SIZE} /> : null}
        </Group>
      </Modal>
    </Group>
  );
}
