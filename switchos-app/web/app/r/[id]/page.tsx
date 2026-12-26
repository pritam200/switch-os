import { Suspense } from "react";
import { Loading } from "@/components/ui";
import { PublicReport } from "./public-report";

export default function PublicReportPage() {
  return (
    <Suspense fallback={<Loading />}>
      <PublicReport />
    </Suspense>
  );
}
