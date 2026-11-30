import React from 'react';
import {AbsoluteFill, Img, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, SIZE} from '../brand';
import {IMG} from '../assets';

// Dish selection showcase with Firebase callouts
const DISHES = [
  {name: 'Tonkatsu', size: 'L', price: '¥1,850', allergen: '🌾'},
  {name: 'Edamame', size: 'M', price: '¥580', allergen: '🌱'},
  {name: 'Miso Soup', size: 'S', price: '¥320', allergen: '🦐'},
];

export const DishSelection: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  const headerIn = spring({frame, fps, config: {damping: 10}});
  const dishesIn = interpolate(frame, [15, 60], [0, 1], {extrapolateRight: 'clamp'});
  const badgeIn = interpolate(frame, [100, 130], [0, 1], {extrapolateRight: 'clamp'});

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pine, paddingTop: SIZE.safeTop + 60}}>
      {/* The real printed menu, dimmed behind the card list. */}
      <Img
        src={IMG.menuPortrait}
        style={{
          position: 'absolute',
          inset: 0,
          width: '100%',
          height: '100%',
          objectFit: 'cover',
          opacity: 0.22,
        }}
      />
      <AbsoluteFill
        style={{
          background: `linear-gradient(180deg, ${BRAND.pine}E6 0%, ${BRAND.pine}99 55%, ${BRAND.pine}F2 100%)`,
        }}
      />
      {/* Header */}
      <div
        style={{
          fontFamily: FONT,
          fontSize: 54,
          fontWeight: 700,
          color: BRAND.cream,
          paddingLeft: SIZE.safeSide,
          opacity: headerIn,
          transform: `translateY(${interpolate(headerIn, [0, 1], [-20, 0])}px)`,
        }}
      >
        Select dishes
      </div>

      {/* Dish grid */}
      <div
        style={{
          marginTop: 80,
          paddingLeft: SIZE.safeSide,
          paddingRight: SIZE.safeSide,
          display: 'flex',
          flexDirection: 'column',
          gap: 32,
          opacity: dishesIn,
        }}
      >
        {DISHES.map((dish, i) => {
          const itemScale = interpolate(dishesIn, [0, 1], [0.9, 1]);
          return (
            <div
              key={dish.name}
              style={{
                borderRadius: 16,
                border: `3px solid ${BRAND.gold}`,
                backgroundColor: 'rgba(20,42,30,0.88)',
                padding: '32px 40px',
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                transform: `scale(${itemScale})`,
              }}
            >
              <div style={{flex: 1}}>
                <div style={{fontFamily: FONT, fontSize: 36, fontWeight: 700, color: BRAND.cream}}>
                  {dish.name}
                </div>
                <div style={{fontFamily: FONT, fontSize: 24, color: BRAND.goldSoft, marginTop: 8}}>
                  {dish.size} · {dish.allergen}
                </div>
              </div>
              <div style={{fontFamily: FONT, fontSize: 42, fontWeight: 700, color: BRAND.gold}}>
                {dish.price}
              </div>
              <div
                style={{
                  width: 56,
                  height: 56,
                  borderRadius: 28,
                  border: `3px solid ${BRAND.gold}`,
                  display: 'flex',
                  justifyContent: 'center',
                  alignItems: 'center',
                  fontFamily: FONT,
                  fontSize: 32,
                  color: BRAND.gold,
                  marginLeft: 32,
                }}
              >
                ✓
              </div>
            </div>
          );
        })}
      </div>

      {/* Firebase callout badge */}
      <div
        style={{
          position: 'absolute',
          top: SIZE.safeTop + 400,
          right: SIZE.safeSide,
          backgroundColor: 'rgba(201, 161, 94, 0.15)',
          border: `2px solid ${BRAND.gold}`,
          borderRadius: 12,
          padding: '20px 28px',
          opacity: badgeIn,
        }}
      >
        <div style={{fontFamily: FONT, fontSize: 20, fontWeight: 700, color: BRAND.gold}}>
          Firestore
        </div>
        <div style={{fontFamily: FONT, fontSize: 14, color: BRAND.goldSoft, marginTop: 6}}>
          structured menu data
        </div>
      </div>
    </AbsoluteFill>
  );
};
