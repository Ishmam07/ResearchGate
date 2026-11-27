import React, { useEffect, useRef, useState } from 'react';

const DEFAULT_DURATION = 1400;
const formatterCache = new Map();

function formatNumber(value, decimals = 0) {
  const key = String(decimals);
  let formatter = formatterCache.get(key);
  if (!formatter) {
    formatter = new Intl.NumberFormat('en-US', {
      minimumFractionDigits: decimals,
      maximumFractionDigits: decimals,
    });
    formatterCache.set(key, formatter);
  }
  return formatter.format(value);
}

/** A reusable count-up metric used by dashboards, summaries and research cards. */
export function AnimatedNumber({
  value,
  duration = DEFAULT_DURATION,
  suffix = '',
  prefix = '',
  decimals = 0,
  className,
  asSvgTspan = false,
}) {
  const rawValue = value === null || value === undefined ? '' : String(value).trim();
  const target = rawValue === '' ? Number.NaN : Number(rawValue.replace(/,/g, ''));
  const [displayValue, setDisplayValue] = useState(0);
  const previousTarget = useRef(0);

  useEffect(() => {
    if (!Number.isFinite(target)) return undefined;

    const reduceMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if (reduceMotion || duration <= 0) {
      previousTarget.current = target;
      setDisplayValue(target);
      return undefined;
    }

    const from = previousTarget.current;
    let startTime = null;
    let frameId = 0;
    const animate = (now) => {
      if (startTime === null) startTime = now;
      const progress = Math.min(1, (now - startTime) / duration);
      const eased = 1 - Math.pow(1 - progress, 3);
      const nextValue = from + ((target - from) * eased);
      setDisplayValue(nextValue);

      if (progress < 1) {
        frameId = window.requestAnimationFrame(animate);
      } else {
        previousTarget.current = target;
        setDisplayValue(target);
      }
    };

    frameId = window.requestAnimationFrame(animate);
    return () => window.cancelAnimationFrame(frameId);
  }, [target, duration]);

  const Tag = asSvgTspan ? 'tspan' : 'span';
  if (rawValue === '' || !Number.isFinite(target)) {
    return <Tag className={className}>{value ?? '—'}</Tag>;
  }

  return (
    <Tag className={className}>
      {prefix}{formatNumber(displayValue, decimals)}{suffix}
    </Tag>
  );
}

/** Width/height reveal that starts on the same animation frame as AnimatedNumber. */
export function AnimatedProgress({
  value,
  vertical = false,
  className = '',
  style = {},
  duration = DEFAULT_DURATION,
  ariaLabel,
}) {
  const numericValue = Number(value);
  const target = Number.isFinite(numericValue) ? Math.max(0, Math.min(100, numericValue)) : 0;
  const [progress, setProgress] = useState(0);

  useEffect(() => {
    const reduceMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if (reduceMotion || duration <= 0) {
      setProgress(target);
      return undefined;
    }

    setProgress(0);
    const frameId = window.requestAnimationFrame(() => setProgress(target));
    return () => window.cancelAnimationFrame(frameId);
  }, [target, duration]);

  return (
    <span
      className={`rc-animated-progress ${vertical ? 'is-vertical' : ''} ${className}`.trim()}
      style={{ ...style, [vertical ? 'height' : 'width']: `${progress}%`, '--rc-progress-duration': `${duration}ms` }}
      role={ariaLabel ? 'progressbar' : undefined}
      aria-label={ariaLabel}
      aria-valuemin={ariaLabel ? 0 : undefined}
      aria-valuemax={ariaLabel ? 100 : undefined}
      aria-valuenow={ariaLabel ? Math.round(progress) : undefined}
    />
  );
}
