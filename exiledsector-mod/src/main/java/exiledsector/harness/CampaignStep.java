package exiledsector.harness;

abstract class CampaignStep implements HarnessStep {

    @Override
    public final StepOutcome advance(StepContext context) throws Throwable {
        StepOutcome notInCampaign = HarnessCampaign.notInCampaign(name());
        return notInCampaign != null ? notInCampaign : advanceInCampaign(context);
    }

    protected abstract StepOutcome advanceInCampaign(StepContext context) throws Throwable;
}
