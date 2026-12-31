import { defineCollection } from "astro:content";
import { docsLoader } from "@astrojs/starlight/loaders";
import { docsSchema } from "@astrojs/starlight/schema";
import { glob } from "astro/loaders";
import { z } from "astro/zod";

export const collections = {
  docs: defineCollection({ loader: docsLoader(), schema: docsSchema() }),
  news: defineCollection({
    loader: glob({ base: "./src/content/news", pattern: "*.md" }),
    schema: ({ image }) =>
      z
        .object({
          credit: z
            .object({ kind: z.string(), terms: z.string(), title: z.string(), url: z.url() })
            .optional(),
          date: z.coerce.date(),
          /** Drafts show in `pnpm dev` only: a build leaves them out. */
          draft: z.boolean().default(false),
          /** Page with the instructions, relative to the site root. */
          guide: z.object({ label: z.string(), path: z.string() }).optional(),
          images: z
            .array(z.object({ alt: z.string(), src: image() }))
            .max(2)
            .default([]),
          points: z.array(z.object({ copy: z.string(), title: z.string() })).default([]),
          summary: z.string(),
          /** One line for the pill at the top of the landing page. */
          teaser: z.string().optional(),
          title: z.string(),
          /** Release that shipped it, without the "v". Only a draft may leave it out. */
          version: z.string().optional(),
        })
        .refine((post) => post.draft || post.version !== undefined, {
          message: "A published post needs the version that shipped it.",
        }),
  }),
};
